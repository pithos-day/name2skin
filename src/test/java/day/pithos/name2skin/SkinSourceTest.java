package day.pithos.name2skin;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.net.URI;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class SkinSourceTest {

    @Test
    void 指定の形から種類を見分ける() throws SkinException {
        assertEquals(new SkinSource.Account("jeb_"), SkinSource.parse("jeb_"));
        assertEquals(new SkinSource.Account("slim"), SkinSource.parse("slim"));
        assertEquals(new SkinSource.ImageFile("alex.PNG", Optional.empty()), SkinSource.parse("alex.PNG"));
        assertEquals(new SkinSource.ImageFile("my skin.png", Optional.of(Variant.SLIM)),
                SkinSource.parse("my skin.png slim"));
        assertEquals(new SkinSource.ImageUrl(URI.create("https://example.com/a.png"), Optional.of(Variant.CLASSIC)),
                SkinSource.parse("https://example.com/a.png Classic"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"alex.jpg", "two words", "アレックス", "jeb_ slim", "https://exa mple.com/", "ftp://example.com/a"})
    void 解釈できない指定は例外にする(String input) {
        assertThrows(SkinException.class, () -> SkinSource.parse(input));
    }
}
