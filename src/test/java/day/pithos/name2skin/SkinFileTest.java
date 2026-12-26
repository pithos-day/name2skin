package day.pithos.name2skin;

import static day.pithos.name2skin.TestSkins.SKIN;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class SkinFileTest {

    @TempDir
    Path folder;

    private Path path;
    private SkinFile file;

    @BeforeEach
    void setUp() {
        path = folder.resolve("skins.json");
        file = new SkinFile(path);
    }

    @Test
    void 追加した内容がファイルに残る() throws IOException {
        Files.writeString(path, "{}");

        assertEquals(SKIN, file.put("Alex", SKIN).find("Alex").orElseThrow());
        assertEquals(SKIN, file.load().find("Alex").orElseThrow());
    }

    @Test
    void 大文字と小文字だけが違う名前は上書きする() throws IOException {
        Files.writeString(path, "{\"alex\":" + SKIN.toJson() + "}");
        Skin other = TestSkins.skin("b");

        SkinTable table = file.put("Alex", other);

        assertEquals(Set.of("Alex"), table.names());
        assertEquals(other, table.find("Alex").orElseThrow());
        assertTrue(table.warnings().isEmpty());
    }

    @Test
    void 変更しても壊れたエントリを消さない() throws IOException {
        Files.writeString(path, "{\"Broken\":{\"value\":\"x\"},\"Steve\":" + SKIN.toJson() + "}");

        file.put("Alex", SKIN);
        SkinTable table = file.remove("STEVE");

        assertEquals(Set.of("Alex"), table.names());
        assertTrue(Files.readString(path).contains("Broken"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "[]", "null", "{\"Steve\":"})
    void 全体が壊れていれば例外にして上書きしない(String json) throws IOException {
        Files.writeString(path, json);

        assertThrows(IOException.class, () -> file.load());
        assertThrows(IOException.class, () -> file.put("Alex", SKIN));
        assertEquals(json, Files.readString(path));
    }
}
