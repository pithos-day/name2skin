package day.pithos.name2skin;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import java.nio.charset.StandardCharsets;
import java.util.Base64;

/** Mojang の署名付きスキンデータ。 */
record Skin(String value, String signature) {

    /**
     * {@code value} と {@code signature} を持つオブジェクトから作る。
     *
     * @throws IllegalArgumentException スキンのデータとして使えない場合
     */
    static Skin fromJson(JsonElement element) {
        if (!(element instanceof JsonObject object)) {
            throw new IllegalArgumentException("value と signature を持つオブジェクトではありません");
        }
        Skin skin = new Skin(base64Field(object, "value"), base64Field(object, "signature"));
        requireSkinTexture(skin.value());
        return skin;
    }

    JsonObject toJson() {
        JsonObject object = new JsonObject();
        object.addProperty("value", value);
        object.addProperty("signature", signature);
        return object;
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
