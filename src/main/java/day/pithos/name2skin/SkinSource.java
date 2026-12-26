package day.pithos.name2skin;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Pattern;

/** コマンドで指定されたスキンの元。 */
sealed interface SkinSource {

    Pattern PLAYER_NAME = Pattern.compile("[A-Za-z0-9_]{1,16}");

    /** 正規アカウントが使っているスキン。 */
    record Account(String username) implements SkinSource {}

    /** images フォルダーの PNG。variant が空なら MineSkin が画像から判定する。 */
    record ImageFile(String fileName, Optional<Variant> variant) implements SkinSource {}

    /** Web 上の画像。variant が空なら MineSkin が画像から判定する。 */
    record ImageUrl(URI url, Optional<Variant> variant) implements SkinSource {}

    /**
     * {@code <ユーザー名 | PNG ファイル名 | URL> [slim|classic]} を解釈する。ファイル名には空白を使える。
     */
    static SkinSource parse(String input) throws SkinException {
        String target = input.strip();
        Optional<Variant> variant = Optional.empty();
        int lastSpace = target.lastIndexOf(' ');
        if (lastSpace > 0) {
            variant = Variant.fromId(target.substring(lastSpace + 1));
            if (variant.isPresent()) {
                target = target.substring(0, lastSpace).stripTrailing();
            }
        }

        String lower = target.toLowerCase(Locale.ROOT);
        if (lower.startsWith("https://") || lower.startsWith("http://")) {
            return new ImageUrl(parseUrl(target), variant);
        }
        if (lower.endsWith(".png")) {
            return new ImageFile(target, variant);
        }
        if (!PLAYER_NAME.matcher(target).matches()) {
            throw new SkinException("ユーザー名、PNG ファイル名、URL のどれかを指定してください: " + target);
        }
        if (variant.isPresent()) {
            throw new SkinException("ユーザー名を指定したときは、腕の太さは元のスキンと同じになります");
        }
        return new Account(target);
    }

    private static URI parseUrl(String url) throws SkinException {
        try {
            return new URI(url);
        } catch (URISyntaxException e) {
            throw new SkinException("URL が正しくありません: " + url, e);
        }
    }
}
