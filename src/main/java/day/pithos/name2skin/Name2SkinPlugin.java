package day.pithos.name2skin;

import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;
import java.io.IOException;
import java.nio.file.Files;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

public final class Name2SkinPlugin extends JavaPlugin {

    private static final String SKINS_FILE = "skins.json";
    private static final String DEFAULT_VISIBILITY = "unlisted";
    private static final Set<String> VISIBILITIES = Set.of("public", "unlisted", "private");

    private final SkinApplier applier = new SkinApplier();

    private SkinFile skinFile;
    private ImageFolder images;
    private JsonHttp http;
    private MojangClient mojang;
    /** 登録は 1 件ずつ順番に処理し、MineSkin に同時に送らない。 */
    private ExecutorService worker;

    /** 別スレッドからも読むため volatile にする。 */
    private volatile SkinTable skins = SkinTable.EMPTY;
    private volatile MineSkinClient mineSkin;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        if (Files.notExists(getDataPath().resolve(SKINS_FILE))) {
            saveResource(SKINS_FILE, false);
        }
        skinFile = new SkinFile(getDataPath().resolve(SKINS_FILE));
        images = new ImageFolder(getDataPath().resolve("images"));
        http = new JsonHttp("name2skin/" + getPluginMeta().getVersion());
        mojang = new MojangClient(http);
        worker = Executors.newSingleThreadExecutor(Thread.ofPlatform().daemon().name("name2skin").factory());

        try {
            images.create();
        } catch (IOException e) {
            getSLF4JLogger().warn("images フォルダーを作れません", e);
        }
        loadSettings();
        try {
            loadSkins();
        } catch (IOException e) {
            getSLF4JLogger().error("{} を読み込めません。スキンは適用されません", SKINS_FILE, e);
        }

        getServer().getPluginManager().registerEvents(new SkinListener(this::skins, applier), this);
        getLifecycleManager().registerEventHandler(LifecycleEvents.COMMANDS,
                event -> event.registrar().register(new SkinCommand(this).node(), "name2skin の管理"));
    }

    @Override
    public void onDisable() {
        if (worker != null) {
            worker.shutdownNow();
        }
        if (http != null) {
            http.close();
        }
    }

    SkinTable skins() {
        return skins;
    }

    ImageFolder images() {
        return images;
    }

    /** スキンの取得には時間がかかるため別スレッドで行い、結果だけをメインスレッドに戻す。 */
    void setSkin(CommandSender sender, String playerName, String input) {
        SkinSource source;
        try {
            if (!SkinSource.PLAYER_NAME.matcher(playerName).matches()) {
                throw new SkinException("プレイヤー名に使えない名前です: " + playerName);
            }
            source = SkinSource.parse(input);
        } catch (SkinException e) {
            sendError(sender, e.getMessage());
            return;
        }

        sender.sendMessage(Component.text(playerName + " のスキンを登録しています…"));
        worker.execute(() -> {
            try {
                Skin skin = resolve(source);
                skins = skinFile.put(playerName, skin);
                runOnMainThread(() -> {
                    Player player = getServer().getPlayerExact(playerName);
                    if (player != null) {
                        applier.apply(player, skin);
                    }
                    sender.sendMessage(Component.text(playerName + " のスキンを登録しました", NamedTextColor.GREEN));
                });
            } catch (SkinException e) {
                runOnMainThread(() -> sendError(sender, e.getMessage()));
            } catch (IOException e) {
                getSLF4JLogger().error("{} に保存できません", SKINS_FILE, e);
                runOnMainThread(() -> sendError(sender, SKINS_FILE + " に保存できません: " + e.getMessage()));
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            } catch (RuntimeException e) {
                getSLF4JLogger().error("{} のスキンを登録できません", playerName, e);
                runOnMainThread(() -> sendError(sender, "予期しないエラーで登録できませんでした。ログを確認してください"));
            }
        });
    }

    void removeSkin(CommandSender sender, String playerName) {
        if (skins.find(playerName).isEmpty()) {
            sendError(sender, playerName + " は登録されていません");
            return;
        }
        try {
            skins = skinFile.remove(playerName);
        } catch (IOException e) {
            getSLF4JLogger().error("{} から削除できません", SKINS_FILE, e);
            sendError(sender, SKINS_FILE + " から削除できません: " + e.getMessage());
            return;
        }
        Player player = getServer().getPlayerExact(playerName);
        if (player != null) {
            applier.clear(player);
        }
        sender.sendMessage(Component.text(playerName + " のスキンの登録を消しました", NamedTextColor.GREEN));
    }

    /** skins.json の読み込みに失敗した場合は、読み込み済みのスキンをそのまま使い続ける。 */
    void reload(CommandSender sender) {
        reloadConfig();
        loadSettings();
        try {
            loadSkins();
        } catch (IOException e) {
            getSLF4JLogger().error("{} を再読み込みできません", SKINS_FILE, e);
            sendError(sender, "再読み込みに失敗しました。以前のスキンを使い続けます: " + e.getMessage());
            return;
        }
        int ignored = skins.warnings().size();
        String suffix = ignored == 0 ? "" : "（" + ignored + " 件を無視。詳細はログを参照）";
        sender.sendMessage(Component.text(
                skins.size() + " 人分のスキンを再読み込みしました" + suffix + "。次のログインから適用されます"));
    }

    private Skin resolve(SkinSource source) throws SkinException, InterruptedException {
        return switch (source) {
            case SkinSource.Account account -> mojang.fetch(account.username());
            case SkinSource.ImageFile file -> mineSkin.register(images.read(file.fileName()), file.variant());
            case SkinSource.ImageUrl image -> mineSkin.register(image.url(), image.variant());
        };
    }

    private void loadSettings() {
        String apiKey = getConfig().getString("mineskin.api-key", "").strip();
        String visibility = getConfig().getString("mineskin.visibility", DEFAULT_VISIBILITY);
        if (!VISIBILITIES.contains(visibility)) {
            getSLF4JLogger().warn("mineskin.visibility の値が正しくないため {} を使います: {}", DEFAULT_VISIBILITY, visibility);
            visibility = DEFAULT_VISIBILITY;
        }
        mineSkin = new MineSkinClient(http, apiKey, visibility);
    }

    private void loadSkins() throws IOException {
        SkinTable loaded = skinFile.load();
        loaded.warnings().forEach(warning ->
                getSLF4JLogger().warn("{} のエントリを無視しました: {}", SKINS_FILE, warning));
        skins = loaded;
        getSLF4JLogger().info("{} 人分のスキンを読み込みました", loaded.size());
    }

    private void runOnMainThread(Runnable task) {
        if (isEnabled()) {
            getServer().getScheduler().runTask(this, task);
        }
    }

    private static void sendError(CommandSender sender, String message) {
        sender.sendMessage(Component.text(message, NamedTextColor.RED));
    }
}
