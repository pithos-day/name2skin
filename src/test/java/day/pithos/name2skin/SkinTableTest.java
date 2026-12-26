package day.pithos.name2skin;

import static day.pithos.name2skin.TestSkins.SKIN;
import static day.pithos.name2skin.TestSkins.base64;
import static day.pithos.name2skin.TestSkins.entry;
import static day.pithos.name2skin.TestSkins.json;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class SkinTableTest {

    @Test
    void 名前の大文字と小文字を区別せずに見つける() {
        SkinTable table = SkinTable.fromJson(json("{\"Steve\":" + SKIN.toJson() + "}"));

        assertEquals(SKIN, table.find("sTEVE").orElseThrow());
        assertTrue(table.find("Alex").isEmpty());
        assertEquals(Set.of("Steve"), table.names());
    }

    @Test
    void 壊れたエントリだけを無視する() {
        String value = SKIN.value();
        String signature = SKIN.signature();
        SkinTable table = SkinTable.fromJson(json("{"
                + "\"Good\":" + entry(value, signature) + ","
                + "\"NotObject\":\"text\","
                + "\"NoSignature\":{\"value\":\"" + value + "\"},"
                + "\"NullValue\":{\"value\":null,\"signature\":\"" + signature + "\"},"
                + "\"NotBase64\":" + entry("%%%", signature) + ","
                + "\"NotJson\":" + entry(base64("{broken"), signature) + ","
                + "\"NoTexture\":" + entry(base64("{}"), signature) + "}"));

        assertEquals(Set.of("Good"), table.names());
        assertEquals(1, table.size());
        assertEquals(6, table.warnings().size());
    }

    @Test
    void 大文字と小文字だけが違う名前は先の方を使う() {
        SkinTable table = SkinTable.fromJson(json(
                "{\"Steve\":" + SKIN.toJson() + ",\"steve\":" + TestSkins.skin("b").toJson() + "}"));

        assertEquals(SKIN, table.find("Steve").orElseThrow());
        assertEquals(1, table.warnings().size());
    }

    @Test
    void 同梱するのはデフォルトスキンのサンプルだけ() throws IOException {
        try (InputStream in = SkinTable.class.getResourceAsStream("/skins.json")) {
            SkinTable table = SkinTable.fromJson(json(new String(in.readAllBytes(), StandardCharsets.UTF_8)));

            assertEquals(List.of(), table.warnings());
            assertEquals(Set.of("Steve", "Alex", "Ari", "Efe", "Kai", "Makena", "Noor", "Sunny", "Zuri"), table.names());
        }
    }
}
