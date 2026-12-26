package day.pithos.name2skin;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.charset.StandardCharsets;
import java.util.Base64;

final class TestSkins {

    static final Skin SKIN = skin("a");

    private TestSkins() {}

    static Skin skin(String id) {
        return new Skin(base64("{\"textures\":{\"SKIN\":{\"url\":\"http://example.com/" + id + "\"}}}"), base64(id));
    }

    static String entry(String value, String signature) {
        return "{\"value\":\"" + value + "\",\"signature\":\"" + signature + "\"}";
    }

    static String base64(String text) {
        return Base64.getEncoder().encodeToString(text.getBytes(StandardCharsets.UTF_8));
    }

    static JsonObject json(String text) {
        return JsonParser.parseString(text).getAsJsonObject();
    }
}
