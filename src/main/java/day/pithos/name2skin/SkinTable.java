package day.pithos.name2skin;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/** プレイヤー名とスキンの対応表。名前の大文字と小文字は区別しない。 */
final class SkinTable {

    static final SkinTable EMPTY = new SkinTable(Map.of(), List.of());

    private final Map<String, Skin> skins;
    private final List<String> warnings;

    private SkinTable(Map<String, Skin> skins, List<String> warnings) {
        this.skins = Map.copyOf(skins);
        this.warnings = List.copyOf(warnings);
    }

    /**
     * @throws IOException ファイルを読めない、または全体が JSON オブジェクトとして解釈できない場合
     */
    static SkinTable load(Path file) throws IOException {
        return parse(Files.readString(file, StandardCharsets.UTF_8));
    }

    /** 壊れたエントリは読み飛ばし、理由を {@link #warnings()} に残す。 */
    static SkinTable parse(String json) throws IOException {
        Map<String, Skin> skins = new HashMap<>();
        List<String> warnings = new ArrayList<>();
        for (Map.Entry<String, JsonElement> entry : parseObject(json).entrySet()) {
            String name = entry.getKey();
            try {
                Skin skin = parseSkin(entry.getValue());
                if (skins.putIfAbsent(key(name), skin) != null) {
                    warnings.add(name + ": 大文字と小文字だけが違う名前が既にあります");
                }
            } catch (IllegalArgumentException e) {
                warnings.add(name + ": " + e.getMessage());
            }
        }
        return new SkinTable(skins, warnings);
    }

    Optional<Skin> find(String playerName) {
        return Optional.ofNullable(skins.get(key(playerName)));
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

    private static JsonObject parseObject(String json) throws IOException {
        try {
            if (JsonParser.parseString(json) instanceof JsonObject object) {
                return object;
            }
        } catch (JsonParseException e) {
            throw new IOException("JSON の構文が正しくありません: " + e.getMessage(), e);
        }
        throw new IOException("最上位が JSON オブジェクトではありません");
    }

    private static Skin parseSkin(JsonElement element) {
        if (!(element instanceof JsonObject object)) {
            throw new IllegalArgumentException("value と signature を持つオブジェクトではありません");
        }
        Skin skin = new Skin(base64Field(object, "value"), base64Field(object, "signature"));
        requireSkinTexture(skin.value());
        return skin;
    }

    private static String base64Field(JsonObject object, String field) {
        JsonElement element = object.get(field);
        if (element == null || !element.isJsonPrimitive() || element.getAsString().isEmpty()) {
            throw new IllegalArgumentException(field + " がありません");
        }
        String text = element.getAsString();
        try {
            Base64.getDecoder().decode(text);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException(field + " が Base64 ではありません", e);
        }
        return text;
    }

    private static void requireSkinTexture(String value) {
        String decoded = new String(Base64.getDecoder().decode(value), StandardCharsets.UTF_8);
        try {
            if (JsonParser.parseString(decoded) instanceof JsonObject root
                    && root.get("textures") instanceof JsonObject textures
                    && textures.get("SKIN") instanceof JsonObject skin
                    && skin.has("url")) {
                return;
            }
        } catch (JsonParseException e) {
            throw new IllegalArgumentException("value の中身が JSON ではありません", e);
        }
        throw new IllegalArgumentException("value にスキンの URL が含まれていません");
    }
}
