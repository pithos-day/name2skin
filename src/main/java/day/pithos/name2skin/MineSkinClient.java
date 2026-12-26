package day.pithos.name2skin;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpRequest;
import java.net.http.HttpRequest.BodyPublishers;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** 画像を MineSkin に登録し、署名付きのスキンデータを受け取る。 */
final class MineSkinClient {

    /** 待ち時間。テストでは短くする。 */
    record Timing(Duration poll, Duration retry, Duration jobTimeout, Duration maxRateLimitWait) {

        static final Timing DEFAULT = new Timing(
                Duration.ofMillis(1500), Duration.ofSeconds(5), Duration.ofMinutes(2), Duration.ofMinutes(1));
    }

    private record Body(String contentType, byte[] content) {}

    private static final int MAX_ATTEMPTS = 4;

    private final JsonHttp http;
    private final URI api;
    private final String apiKey;
    private final String visibility;
    private final Timing timing;

    MineSkinClient(JsonHttp http, String apiKey, String visibility) {
        this(http, URI.create("https://api.mineskin.org"), apiKey, visibility, Timing.DEFAULT);
    }

    MineSkinClient(JsonHttp http, URI api, String apiKey, String visibility, Timing timing) {
        this.http = http;
        this.api = api;
        this.apiKey = apiKey;
        this.visibility = visibility;
        this.timing = timing;
    }

    Skin register(URI imageUrl, Optional<Variant> variant) throws SkinException, InterruptedException {
        requireApiKey();
        JsonObject json = new JsonObject();
        json.addProperty("url", imageUrl.toString());
        json.addProperty("visibility", visibility);
        variant.ifPresent(v -> json.addProperty("variant", v.id()));
        return generate(new Body("application/json", json.toString().getBytes(StandardCharsets.UTF_8)));
    }

    Skin register(byte[] png, Optional<Variant> variant) throws SkinException, InterruptedException {
        requireApiKey();
        return generate(multipart(png, variant));
    }

    /** 不正な文字を含むキーをヘッダーに渡すと、例外のメッセージにキーが出てしまうため、先に確かめる。 */
    private void requireApiKey() throws SkinException {
        if (apiKey.isEmpty()) {
            throw new SkinException("PNG や URL から登録するには、config.yml に MineSkin の API キーを設定してください");
        }
        if (!apiKey.chars().allMatch(c -> c > ' ' && c < 0x7f)) {
            throw new SkinException("config.yml の API キーに使えない文字が含まれています");
        }
    }

    /** 生成は Mojang 側の混雑などで一時的に失敗することがあるため、何度か試す。 */
    private Skin generate(Body body) throws SkinException, InterruptedException {
        for (int attempt = 1; ; attempt++) {
            JsonObject result = awaitJob(send(http.request(api.resolve("/v2/queue"))
                    .header("Content-Type", body.contentType())
                    .POST(BodyPublishers.ofByteArray(body.content()))));
            if (result.get("skin") instanceof JsonObject skin) {
                return parseSkin(skin);
            }
            if (attempt == MAX_ATTEMPTS) {
                throw new SkinException("MineSkin での生成に失敗しました: " + errors(result));
            }
            Thread.sleep(timing.retry());
        }
    }

    /** ジョブが終わるまで待つ。失敗した場合は skin を含まない応答を返す。 */
    private JsonObject awaitJob(JsonObject response) throws SkinException, InterruptedException {
        long deadline = System.nanoTime() + timing.jobTimeout().toNanos();
        JsonObject current = response;
        while (!current.has("skin")) {
            if (!(current.get("job") instanceof JsonObject job) || !job.has("id") || !job.has("status")) {
                throw new SkinException("MineSkin の応答を解釈できません");
            }
            if (job.get("status").getAsString().equals("failed")) {
                return current;
            }
            if (System.nanoTime() > deadline) {
                throw new SkinException("MineSkin での生成が時間内に終わりませんでした");
            }
            Thread.sleep(timing.poll());
            current = send(http.request(api.resolve("/v2/queue/" + job.get("id").getAsString())));
        }
        return current;
    }

    private JsonObject send(HttpRequest.Builder builder) throws SkinException, InterruptedException {
        HttpRequest request = builder.header("Authorization", "Bearer " + apiKey).build();
        for (int attempt = 1; ; attempt++) {
            Duration wait = timing.retry();
            try {
                JsonHttp.Response response = http.send(request);
                if (response.isSuccess()) {
                    return response.body();
                }
                String reason = "HTTP " + response.status() + " " + errors(response.body());
                switch (response.status()) {
                    case 401, 403 -> throw new SkinException("MineSkin の API キーが無効か、権限がありません: " + reason);
                    case 429 -> wait = rateLimitWait(response);
                    default -> {
                        if (response.status() < 500) {
                            throw new SkinException("MineSkin に拒否されました: " + reason);
                        }
                    }
                }
                if (attempt == MAX_ATTEMPTS) {
                    throw new SkinException("MineSkin がエラーを返しました: " + reason);
                }
            } catch (IOException e) {
                if (attempt == MAX_ATTEMPTS) {
                    throw new SkinException("MineSkin に接続できません", e);
                }
            }
            Thread.sleep(wait);
        }
    }

    private Duration rateLimitWait(JsonHttp.Response response) throws SkinException {
        long seconds;
        try {
            seconds = response.headers().firstValueAsLong("Retry-After").orElse(0);
        } catch (NumberFormatException e) {
            seconds = 0;
        }
        Duration wait = Duration.ofSeconds(seconds);
        if (wait.compareTo(timing.maxRateLimitWait()) > 0) {
            String resumeAt = LocalTime.now().plus(wait).plusMinutes(1).format(DateTimeFormatter.ofPattern("HH:mm"));
            throw new SkinException("MineSkin の回数制限に達しました。" + resumeAt + " 以降にやり直してください");
        }
        return wait.compareTo(timing.retry()) > 0 ? wait : timing.retry();
    }

    private static Skin parseSkin(JsonObject skin) throws SkinException {
        if (skin.get("texture") instanceof JsonObject texture) {
            try {
                return Skin.fromJson(texture.get("data"));
            } catch (IllegalArgumentException e) {
                throw new SkinException("MineSkin の応答を解釈できません: " + e.getMessage(), e);
            }
        }
        throw new SkinException("MineSkin の応答を解釈できません");
    }

    private static String errors(JsonObject body) {
        List<String> messages = new ArrayList<>();
        if (body.get("errors") instanceof JsonArray errors) {
            for (JsonElement element : errors) {
                if (element instanceof JsonObject error && error.has("message")) {
                    messages.add(error.get("message").getAsString());
                }
            }
        }
        return messages.isEmpty() ? "理由は不明です" : String.join(", ", messages);
    }

    private Body multipart(byte[] png, Optional<Variant> variant) {
        String boundary = "name2skin-" + UUID.randomUUID();
        StringBuilder head = new StringBuilder();
        appendField(head, boundary, "visibility", visibility);
        variant.ifPresent(v -> appendField(head, boundary, "variant", v.id()));
        head.append("--").append(boundary).append("\r\n")
                .append("Content-Disposition: form-data; name=\"file\"; filename=\"skin.png\"\r\n")
                .append("Content-Type: image/png\r\n\r\n");

        ByteArrayOutputStream content = new ByteArrayOutputStream();
        content.writeBytes(head.toString().getBytes(StandardCharsets.UTF_8));
        content.writeBytes(png);
        content.writeBytes(("\r\n--" + boundary + "--\r\n").getBytes(StandardCharsets.UTF_8));
        return new Body("multipart/form-data; boundary=" + boundary, content.toByteArray());
    }

    private static void appendField(StringBuilder out, String boundary, String name, String value) {
        out.append("--").append(boundary).append("\r\n")
                .append("Content-Disposition: form-data; name=\"").append(name).append("\"\r\n\r\n")
                .append(value).append("\r\n");
    }
}
