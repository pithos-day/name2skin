package day.pithos.name2skin;

import com.destroystokyo.paper.profile.PlayerProfile;
import com.destroystokyo.paper.profile.ProfileProperty;
import java.util.function.Supplier;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerPreLoginEvent;

/** ログイン前のプロフィールにスキンを差し込む。 */
final class SkinListener implements Listener {

    private final Supplier<SkinTable> skins;

    SkinListener(Supplier<SkinTable> skins) {
        this.skins = skins;
    }

    @EventHandler
    void onPreLogin(AsyncPlayerPreLoginEvent event) {
        skins.get().find(event.getName()).ifPresent(skin -> {
            PlayerProfile profile = event.getPlayerProfile();
            profile.setProperty(new ProfileProperty("textures", skin.value(), skin.signature()));
            event.setPlayerProfile(profile);
        });
    }
}
