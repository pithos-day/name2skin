package day.pithos.name2skin;

import static day.pithos.name2skin.TestSkins.SKIN;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.net.URI;
import java.time.Duration;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class MineSkinClientTest {

    private static final String WAITING = "{\"job\":{\"id\":\"j1\",\"status\":\"waiting\"}}";
    private static final String FAILED =
            "{\"job\":{\"id\":\"j1\",\"status\":\"failed\"},\"errors\":[{\"message\":\"busy\"}]}";
    private static final String COMPLETED = "{\"job\":{\"id\":\"j1\",\"status\":\"completed\"},"
            + "\"skin\":{\"texture\":{\"data\":" + SKIN.toJson() + "}}}";
    private static final byte[] PNG = {'P', 'N', 'G'};

    private FakeApi api;
    private JsonHttp http;

    @BeforeEach
    void setUp() throws IOException {
        api = new FakeApi();
        http = new JsonHttp("test");
    }

    @AfterEach
    void tearDown() {
        http.close();
        api.close();
    }

    @Test
    void PNGを送ってジョブの完了を待つ() throws Exception {
        api.reply(202, WAITING).reply(200, WAITING).reply(200, COMPLETED);

        assertEquals(SKIN, client("key").register(PNG, Optional.of(Variant.SLIM)));

        FakeApi.Request submit = api.requests.getFirst();
        assertEquals("POST", submit.method());
        assertEquals("/v2/queue", submit.path());
        assertEquals("Bearer key", submit.authorization());
        assertTrue(submit.body().contains("name=\"variant\"\r\n\r\nslim\r\n"));
        assertTrue(submit.body().contains("name=\"visibility\"\r\n\r\nunlisted\r\n"));
        assertTrue(submit.body().contains("\r\n\r\nPNG\r\n--"));
        assertEquals("/v2/queue/j1", api.requests.getLast().path());
    }

    @Test
    void URLはJSONで送り指定がなければ腕の太さを付けない() throws Exception {
        api.reply(200, COMPLETED);

        client("key").register(URI.create("https://example.com/a.png"), Optional.empty());

        assertEquals("{\"url\":\"https://example.com/a.png\",\"visibility\":\"unlisted\"}",
                api.requests.getFirst().body());
    }

    @Test
    void 一時的な失敗はやり直す() throws Exception {
        api.reply(202, FAILED).reply(503, "").rateLimited(0).reply(200, COMPLETED);

        assertEquals(SKIN, client("key").register(PNG, Optional.empty()));
        assertEquals(4, api.requests.size());
    }

    @Test
    void 失敗が続けば理由を伝えてあきらめる() {
        api.reply(202, FAILED).reply(202, FAILED).reply(202, FAILED).reply(202, FAILED);

        assertTrue(failure("key").contains("busy"));
        assertEquals(4, api.requests.size());
    }

    @Test
    void 長い回数制限では待たずに終わる() {
        api.rateLimited(2616);

        assertTrue(failure("key").contains("以降にやり直してください"));
        assertEquals(1, api.requests.size());
    }

    @Test
    void 拒否された場合はやり直さない() {
        api.reply(401, "{}");
        assertTrue(failure("key").contains("API キーが無効"));

        api.reply(400, "{\"errors\":[{\"message\":\"bad image\"}]}");
        assertTrue(failure("key").contains("bad image"));
        assertEquals(2, api.requests.size());
    }

    @Test
    void APIキーが使えなければ送信せずキーも表示しない() {
        assertTrue(failure("").contains("config.yml"));
        assertFalse(failure("se\ncret").contains("cret"));
        assertTrue(api.requests.isEmpty());
    }

    private String failure(String apiKey) {
        return assertThrows(SkinException.class, () -> client(apiKey).register(PNG, Optional.empty())).getMessage();
    }

    private MineSkinClient client(String apiKey) {
        Duration shortWait = Duration.ofMillis(5);
        return new MineSkinClient(http, api.uri(), apiKey, "unlisted",
                new MineSkinClient.Timing(shortWait, shortWait, Duration.ofSeconds(5), Duration.ofMinutes(1)));
    }
}
