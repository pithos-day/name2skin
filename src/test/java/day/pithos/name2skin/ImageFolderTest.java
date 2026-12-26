package day.pithos.name2skin;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ImageFolderTest {

    @TempDir
    Path root;

    @Test
    void フォルダーの中のPNGだけを読む() throws Exception {
        ImageFolder images = new ImageFolder(root.resolve("images"));
        images.create();
        Files.write(root.resolve("secret.png"), new byte[] {1});
        Files.write(root.resolve("images/a.png"), new byte[] {2});
        Files.write(root.resolve("images/b.txt"), new byte[] {3});

        assertEquals(List.of("a.png"), images.fileNames());
        assertArrayEquals(new byte[] {2}, images.read("a.png"));
        for (String name : List.of("../secret.png", root.resolve("secret.png").toString(), "b.txt", "none.png")) {
            assertThrows(SkinException.class, () -> images.read(name), name);
        }
    }
}
