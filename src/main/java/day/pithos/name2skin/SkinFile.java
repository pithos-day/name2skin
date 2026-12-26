package day.pithos.name2skin;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/**
 * skins.json の読み書き。
 *
 * <p>変更のたびにファイルを読み直すので、手で編集した内容や壊れたエントリは消えずに残る。
 */
final class SkinFile {

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

    private final Path file;

    SkinFile(Path file) {
        this.file = file;
    }

    /**
     * @throws IOException ファイルを読めない、または全体が JSON オブジェクトとして解釈できない場合
     */
    synchronized SkinTable load() throws IOException {
        return SkinTable.fromJson(read());
    }

    /** スキンを追加または上書きし、変更後の対応表を返す。 */
    synchronized SkinTable put(String playerName, Skin skin) throws IOException {
        JsonObject root = read();
        removeIgnoringCase(root, playerName);
        root.add(playerName, skin.toJson());
        write(root);
        return SkinTable.fromJson(root);
    }

    /** スキンを消し、変更後の対応表を返す。 */
    synchronized SkinTable remove(String playerName) throws IOException {
        JsonObject root = read();
        if (removeIgnoringCase(root, playerName)) {
            write(root);
        }
        return SkinTable.fromJson(root);
    }

    private static boolean removeIgnoringCase(JsonObject root, String playerName) {
        return root.keySet().removeIf(playerName::equalsIgnoreCase);
    }

    private JsonObject read() throws IOException {
        try {
            if (JsonParser.parseString(Files.readString(file, StandardCharsets.UTF_8)) instanceof JsonObject object) {
                return object;
            }
        } catch (JsonParseException e) {
            throw new IOException("JSON の構文が正しくありません: " + e.getMessage(), e);
        }
        throw new IOException("最上位が JSON オブジェクトではありません");
    }

    /** 書き込みの途中で止まっても元のファイルが壊れないように、一時ファイルを経由する。 */
    private void write(JsonObject root) throws IOException {
        Path target = file.toRealPath();
        Path temporary = target.resolveSibling(target.getFileName() + ".tmp");
        Files.writeString(temporary, GSON.toJson(root) + "\n", StandardCharsets.UTF_8);
        Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
    }
}
