package day.pithos.name2skin;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.tree.LiteralCommandNode;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.command.CommandSender;
import org.bukkit.plugin.java.JavaPlugin;

public final class Name2SkinPlugin extends JavaPlugin {

    private static final String SKINS_FILE = "skins.json";

    /** ログイン処理は非同期スレッドから読むため volatile にする。 */
    private volatile SkinTable skins = SkinTable.EMPTY;

    @Override
    public void onEnable() {
        if (Files.notExists(skinsFile())) {
            saveResource(SKINS_FILE, false);
        }
        try {
            loadSkins();
        } catch (IOException e) {
            getSLF4JLogger().error("{} を読み込めません。スキンは適用されません", SKINS_FILE, e);
        }

        getServer().getPluginManager().registerEvents(new SkinListener(() -> skins), this);
        getLifecycleManager().registerEventHandler(LifecycleEvents.COMMANDS,
                event -> event.registrar().register(command(), "name2skin の管理"));
    }

    private Path skinsFile() {
        return getDataPath().resolve(SKINS_FILE);
    }

    private void loadSkins() throws IOException {
        SkinTable loaded = SkinTable.load(skinsFile());
        loaded.warnings().forEach(warning ->
                getSLF4JLogger().warn("{} のエントリを無視しました: {}", SKINS_FILE, warning));
        skins = loaded;
        getSLF4JLogger().info("{} 人分のスキンを読み込みました", loaded.size());
    }

    private LiteralCommandNode<CommandSourceStack> command() {
        return Commands.literal("name2skin")
                .requires(source -> source.getSender().hasPermission("name2skin.reload"))
                .then(Commands.literal("reload").executes(context -> reload(context.getSource().getSender())))
                .build();
    }

    /** 失敗した場合は、読み込み済みのスキンをそのまま使い続ける。 */
    private int reload(CommandSender sender) {
        try {
            loadSkins();
        } catch (IOException e) {
            getSLF4JLogger().error("{} を再読み込みできません", SKINS_FILE, e);
            sender.sendMessage(Component.text(
                    "再読み込みに失敗しました。以前のスキンを使い続けます: " + e.getMessage(), NamedTextColor.RED));
            return 0;
        }
        int ignored = skins.warnings().size();
        String suffix = ignored == 0 ? "" : "（" + ignored + " 件を無視。詳細はログを参照）";
        sender.sendMessage(Component.text(
                skins.size() + " 人分のスキンを再読み込みしました" + suffix + "。次のログインから適用されます"));
        return Command.SINGLE_SUCCESS;
    }
}
