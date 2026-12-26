package day.pithos.name2skin;

import com.destroystokyo.paper.profile.PlayerProfile;
import java.util.function.Supplier;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerPreLoginEvent;
import org.bukkit.event.player.PlayerJoinEvent;

/** ログインするプレイヤーにスキンを適用する。 */
final class SkinListener implements Listener {

    private final Supplier<SkinTable> skins;
    private final SkinApplier applier;

    SkinListener(Supplier<SkinTable> skins, SkinApplier applier) {
        this.skins = skins;
        this.applier = applier;
    }

    @EventHandler
    void onPreLogin(AsyncPlayerPreLoginEvent event) {
        skins.get().find(event.getName()).ifPresent(skin -> {
            PlayerProfile profile = event.getPlayerProfile();
            applier.setSkin(profile, skin);
            event.setPlayerProfile(profile);
        });
    }

    /** 登録を消したプレイヤーにも、サーバーのキャッシュから以前のスキンが付くことがあるので外す。 */
    @EventHandler(priority = EventPriority.LOWEST)
    void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        if (skins.get().find(player.getName()).isEmpty()) {
            applier.clear(player);
        }
    }
}
