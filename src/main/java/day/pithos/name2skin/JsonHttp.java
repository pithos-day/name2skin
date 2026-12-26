package day.pithos.name2skin;

import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpHeaders;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

/** JSON を返す API 用の HTTP クライアント。 */
final class JsonHttp implements AutoCloseable {

    /** 本文が空か JSON オブジェクトでなければ、body は空のオブジェクトになる。 */
    record Response(int status, HttpHeaders headers, JsonObject body) {

        boolean isSuccess() {
            return status >= 200 && status < 300;
        }
    }

    private final HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
    private final String userAgent;

    JsonHttp(String userAgent) {
        this.userAgent = userAgent;
    }

    HttpRequest.Builder request(URI uri) {
        return HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(30)).header("User-Agent", userAgent);
    }

    Response send(HttpRequest request) throws IOException, InterruptedException {
        HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
        return new Response(response.statusCode(), response.headers(), parse(response.body()));
    }

    /** 通信中のリクエストを待たずに終わる。 */
    @Override
    public void close() {
        client.shutdownNow();
    }

    private static JsonObject parse(String body) {
        try {
            return JsonParser.parseString(body) instanceof JsonObject object ? object : new JsonObject();
        } catch (JsonParseException e) {
            return new JsonObject();
        }
    }
}
