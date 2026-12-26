package day.pithos.name2skin;

import java.util.Arrays;
import java.util.Locale;
import java.util.Optional;

/** 腕の太さ。 */
enum Variant {
    SLIM,
    CLASSIC;

    /** コマンドと MineSkin の API で使う表記。 */
    String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    static Optional<Variant> fromId(String id) {
        return Arrays.stream(values()).filter(variant -> variant.id().equalsIgnoreCase(id)).findFirst();
    }
}
