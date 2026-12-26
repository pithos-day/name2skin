package day.pithos.name2skin;

/** スキンを用意できなかった。メッセージはコマンドの実行者にそのまま表示する。 */
final class SkinException extends Exception {

    private static final long serialVersionUID = 1L;

    SkinException(String message) {
        super(message);
    }

    SkinException(String message, Throwable cause) {
        super(message, cause);
    }
}
