package day.pithos.name2skin;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;

/** プレイヤー名とスキンの対応表。名前の大文字と小文字は区別しない。 */
final class SkinTable {

    static final SkinTable EMPTY = new SkinTable(Map.of(), Set.of(), List.of());

    private final Map<String, Skin> skins;
    private final Set<String> names;
    private final List<String> warnings;

    private SkinTable(Map<String, Skin> skins, Set<String> names, List<String> warnings) {
        this.skins = Map.copyOf(skins);
        this.names = Set.copyOf(names);
        this.warnings = List.copyOf(warnings);
    }

    /** 壊れたエントリは読み飛ばし、理由を {@link #warnings()} に残す。 */
    static SkinTable fromJson(JsonObject root) {
        Map<String, Skin> skins = new HashMap<>();
        Set<String> names = new TreeSet<>();
        List<String> warnings = new ArrayList<>();
        for (Map.Entry<String, JsonElement> entry : root.entrySet()) {
            String name = entry.getKey();
            try {
                if (skins.putIfAbsent(key(name), Skin.fromJson(entry.getValue())) == null) {
                    names.add(name);
                } else {
                    warnings.add(name + ": 大文字と小文字だけが違う名前が既にあります");
                }
            } catch (IllegalArgumentException e) {
                warnings.add(name + ": " + e.getMessage());
            }
        }
        return new SkinTable(skins, names, warnings);
    }

    Optional<Skin> find(String playerName) {
        return Optional.ofNullable(skins.get(key(playerName)));
    }

    /** ファイルに書かれているとおりの表記の名前。 */
    Set<String> names() {
        return names;
    }

    int size() {
        return skins.size();
    }

    List<String> warnings() {
        return warnings;
    }

    private static String key(String playerName) {
        return playerName.toLowerCase(Locale.ROOT);
    }
}
