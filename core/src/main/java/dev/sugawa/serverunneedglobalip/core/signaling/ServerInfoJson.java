package dev.sugawa.serverunneedglobalip.core.signaling;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.net.InetSocketAddress;

/** serverinfoの本文の変換. */
public final class ServerInfoJson {
    private ServerInfoJson() {}

    /** 本文を読む. */
    public static ServerInfo decode(String body) throws SignalingException {
        try {
            JsonObject json = JsonParser.parseString(body).getAsJsonObject();
            return new ServerInfo(
                    readEndpoint(json, "server"),
                    readEndpoint(json, "server_lan"),
                    textOr(json, "motd", ""),
                    readVersion(json));
        } catch (RuntimeException e) {
            throw new SignalingException("Could not read serverinfo", e);
        }
    }

    /** 本文にする. */
    public static String encode(ServerInfo info) {
        JsonObject version = new JsonObject();
        version.addProperty("name", info.version().name());
        version.addProperty("protocol", info.version().protocol());
        JsonObject json = new JsonObject();
        json.addProperty("server", Ipv4Endpoint.format(info.global()));
        json.addProperty("server_lan", Ipv4Endpoint.format(info.lan()));
        json.addProperty("motd", info.motd());
        json.add("version", version);
        return json.toString();
    }

    /** 必須のアドレスを読む. */
    private static InetSocketAddress readEndpoint(JsonObject json, String key) {
        return Ipv4Endpoint.parse(json.get(key).getAsString()).orElseThrow();
    }

    /** バージョンを読む. 無ければ不明とする. */
    private static GameVersion readVersion(JsonObject json) {
        if (isMissing(json.get("version"))) {
            return new GameVersion("", 0);
        }
        JsonObject version = json.getAsJsonObject("version");
        return new GameVersion(
                textOr(version, "name", ""), Integer.parseInt(textOr(version, "protocol", "0")));
    }

    /** 無くてもよい値を文字列で読む. */
    private static String textOr(JsonObject json, String key, String fallback) {
        JsonElement value = json.get(key);
        return isMissing(value) ? fallback : value.getAsString();
    }

    /** 値が無いか. */
    private static boolean isMissing(JsonElement value) {
        return value == null || value.isJsonNull();
    }
}
