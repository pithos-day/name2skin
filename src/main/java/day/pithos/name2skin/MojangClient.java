package day.pithos.name2skin;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.io.IOException;
import java.net.URI;

/** 正規アカウントが今使っているスキンを、Mojang の公開 API から署名付きで取得する。 */
final class MojangClient {

    private final JsonHttp http;
    private final URI accountApi;
    private final URI sessionApi;

    MojangClient(JsonHttp http) {
        this(http, URI.create("https://api.mojang.com"), URI.create("https://sessionserver.mojang.com"));
    }

    MojangClient(JsonHttp http, URI accountApi, URI sessionApi) {
        this.http = http;
        this.accountApi = accountApi;
        this.sessionApi = sessionApi;
    }

    Skin fetch(String username) throws SkinException, InterruptedException {
        JsonObject account = get(accountApi.resolve("/users/profiles/minecraft/" + username), username);
        if (!account.has("id")) {
            throw notFound(username);
        }
        String id = account.get("id").getAsString();
        JsonObject profile = get(sessionApi.resolve("/session/minecraft/profile/" + id + "?unsigned=false"), username);
        try {
            return Skin.fromJson(texturesProperty(profile));
        } catch (IllegalArgumentException e) {
            throw new SkinException(username + " はスキンを設定していません", e);
        }
    }

    private JsonObject get(URI uri, String username) throws SkinException, InterruptedException {
        JsonHttp.Response response;
        try {
            response = http.send(http.request(uri).build());
        } catch (IOException e) {
            throw new SkinException("Mojang の API に接続できません", e);
        }
        return switch (response.status()) {
            case 200 -> response.body();
            case 204, 404 -> throw notFound(username);
            case 429 -> throw new SkinException("Mojang の API の回数制限に達しました。少し待ってからやり直してください");
            default -> throw new SkinException("Mojang の API がエラーを返しました: HTTP " + response.status());
        };
    }

    private static JsonElement texturesProperty(JsonObject profile) {
        if (profile.get("properties") instanceof JsonArray properties) {
            for (JsonElement element : properties) {
                if (element instanceof JsonObject property
                        && property.has("name")
                        && property.get("name").getAsString().equals("textures")) {
                    return property;
                }
            }
        }
        throw new IllegalArgumentException("textures がありません");
    }

    private static SkinException notFound(String username) {
        return new SkinException(username + " という正規アカウントは見つかりません");
    }
}
