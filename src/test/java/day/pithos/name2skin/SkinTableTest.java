package day.pithos.name2skin;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class SkinTableTest {

    private static final String VALUE = base64("{\"textures\":{\"SKIN\":{\"url\":\"http://example.com/a\"}}}");
    private static final String SIGNATURE = base64("signature");

    @Test
    void 名前の大文字と小文字を区別せずに見つける() throws IOException {
        SkinTable table = SkinTable.parse("{\"Steve\":" + entry(VALUE, SIGNATURE) + "}");

        assertEquals(new Skin(VALUE, SIGNATURE), table.find("sTEVE").orElseThrow());
        assertTrue(table.find("Alex").isEmpty());
    }

    @Test
    void 壊れたエントリだけを無視する() throws IOException {
        SkinTable table = SkinTable.parse("{"
                + "\"Good\":" + entry(VALUE, SIGNATURE) + ","
                + "\"NotObject\":\"text\","
                + "\"NoSignature\":{\"value\":\"" + VALUE + "\"},"
                + "\"NullValue\":{\"value\":null,\"signature\":\"" + SIGNATURE + "\"},"
                + "\"NotBase64\":" + entry("%%%", SIGNATURE) + ","
                + "\"NotJson\":" + entry(base64("{broken"), SIGNATURE) + ","
                + "\"NoTexture\":" + entry(base64("{}"), SIGNATURE) + "}");

        assertEquals(1, table.size());
        assertTrue(table.find("Good").isPresent());
        assertEquals(6, table.warnings().size());
    }

    @Test
    void 大文字と小文字だけが違う名前は先の方を使う() throws IOException {
        String other = base64("other");
        SkinTable table = SkinTable.parse(
                "{\"Steve\":" + entry(VALUE, SIGNATURE) + ",\"steve\":" + entry(VALUE, other) + "}");

        assertEquals(SIGNATURE, table.find("Steve").orElseThrow().signature());
        assertEquals(1, table.warnings().size());
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "[]", "null", "{\"Steve\":"})
    void 全体が壊れていれば例外にする(String json) {
        assertThrows(IOException.class, () -> SkinTable.parse(json));
    }

    @Test
    void 同梱するのはデフォルトスキンのサンプルだけ() throws IOException {
        try (InputStream in = SkinTable.class.getResourceAsStream("/skins.json")) {
            SkinTable table = SkinTable.parse(new String(in.readAllBytes(), StandardCharsets.UTF_8));

            assertEquals(List.of(), table.warnings());
            assertEquals(9, table.size());
            for (String name : List.of("Steve", "Alex", "Ari", "Efe", "Kai", "Makena", "Noor", "Sunny", "Zuri")) {
                assertTrue(table.find(name).isPresent(), name);
            }
        }
    }

    private static String entry(String value, String signature) {
        return "{\"value\":\"" + value + "\",\"signature\":\"" + signature + "\"}";
    }

    private static String base64(String text) {
        return Base64.getEncoder().encodeToString(text.getBytes(StandardCharsets.UTF_8));
    }
}
