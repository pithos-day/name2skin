package day.pithos.name2skin;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

/** 登録に使う PNG を置くフォルダー。 */
final class ImageFolder {

    private final Path folder;

    ImageFolder(Path folder) {
        this.folder = folder;
    }

    void create() throws IOException {
        Files.createDirectories(folder);
    }

    List<String> fileNames() throws IOException {
        try (Stream<Path> files = Files.list(folder)) {
            return files.filter(Files::isRegularFile)
                    .map(file -> file.getFileName().toString())
                    .filter(name -> name.toLowerCase(Locale.ROOT).endsWith(".png"))
                    .sorted()
                    .toList();
        }
    }

    /** フォルダーの外を指す名前を読まないように、一覧にある名前だけを受け付ける。 */
    byte[] read(String fileName) throws SkinException {
        try {
            if (!fileNames().contains(fileName)) {
                throw new SkinException("images フォルダーに " + fileName + " がありません");
            }
            return Files.readAllBytes(folder.resolve(fileName));
        } catch (IOException e) {
            throw new SkinException(fileName + " を読み込めません", e);
        }
    }
}
