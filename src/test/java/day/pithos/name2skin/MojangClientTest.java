package day.pithos.name2skin;

import static day.pithos.name2skin.TestSkins.SKIN;
import static day.pithos.name2skin.TestSkins.base64;
import static day.pithos.name2skin.TestSkins.entry;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class MojangClientTest {

    private FakeApi api;
    private JsonHttp http;
    private MojangClient client;

    @BeforeEach
    void setUp() throws IOException {
        api = new FakeApi();
        http = new JsonHttp("test");
        client = new MojangClient(http, api.uri(), api.uri());
    }

    @AfterEach
    void tearDown() {
        http.close();
        api.close();
    }

    @Test
    void 署名付きのスキンを取得する() throws Exception {
        api.reply(200, "{\"id\":\"abc\",\"name\":\"jeb_\"}").reply(200, profile(SKIN.value()));

        assertEquals(SKIN, client.fetch("jeb_"));
        assertEquals("/users/profiles/minecraft/jeb_", api.requests.get(0).path());
        assertEquals("/session/minecraft/profile/abc?unsigned=false", api.requests.get(1).path());
    }

    @Test
    void 見つからない場合とスキンがない場合は理由を伝える() {
        api.reply(404, "{}");
        assertMessage("見つかりません");

        api.reply(200, "{\"id\":\"abc\"}").reply(200, profile(base64("{\"textures\":{}}")));
        assertMessage("スキンを設定していません");

        api.reply(429, "");
        assertMessage("回数制限");
    }

    private void assertMessage(String expected) {
        String message = assertThrows(SkinException.class, () -> client.fetch("jeb_")).getMessage();
        assertTrue(message.contains(expected), message);
    }

    private static String profile(String value) {
        String property = entry(value, SKIN.signature()).replaceFirst("\\{", "{\"name\":\"textures\",");
        return "{\"id\":\"abc\",\"properties\":[" + property + "]}";
    }
}
