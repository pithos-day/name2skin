package day.pithos.name2skin;

import com.destroystokyo.paper.profile.PlayerProfile;
import com.destroystokyo.paper.profile.ProfileProperty;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.entity.Player;

/** プロフィールのスキンを書き換える。自分が付けたスキンを覚えておき、それ以外は外さない。 */
final class SkinApplier {

    private static final String TEXTURES = "textures";

    private final Set<String> appliedValues = ConcurrentHashMap.newKeySet();

    void setSkin(PlayerProfile profile, Skin skin) {
        appliedValues.add(skin.value());
        profile.setProperty(new ProfileProperty(TEXTURES, skin.value(), skin.signature()));
    }

    void apply(Player player, Skin skin) {
        PlayerProfile profile = player.getPlayerProfile();
        setSkin(profile, skin);
        player.setPlayerProfile(profile);
    }

    void clear(Player player) {
        PlayerProfile profile = player.getPlayerProfile();
        boolean appliedByPlugin = profile.getProperties().stream()
                .anyMatch(property -> property.getName().equals(TEXTURES) && appliedValues.contains(property.getValue()));
        if (appliedByPlugin) {
            profile.removeProperty(TEXTURES);
            player.setPlayerProfile(profile);
        }
    }
}
