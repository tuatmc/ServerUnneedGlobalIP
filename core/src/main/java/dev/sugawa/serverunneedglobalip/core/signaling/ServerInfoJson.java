package dev.sugawa.serverunneedglobalip.core.signaling;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.net.InetSocketAddress;
import java.util.Optional;

/** serverinfoの本文の変換. */
public final class ServerInfoJson {
    private ServerInfoJson() {}

    /** 本文を読む. 入れ子が深すぎるJSONも, 読めないものとして扱う. */
    public static ServerInfo decode(String body) throws SignalingException {
        try {
            JsonObject json = JsonParser.parseString(body).getAsJsonObject();
            return new ServerInfo(
                    new ServerAddresses(
                            readEndpoint(json, "server"), readEndpoint(json, "server_lan")),
                    readStatus(json));
        } catch (RuntimeException | StackOverflowError e) {
            throw new SignalingException("Could not read serverinfo", e);
        }
    }

    /** 本文にする. */
    public static String encode(ServerInfo info) {
        JsonObject json = new JsonObject();
        json.addProperty("server", Ipv4Endpoint.format(info.addresses().global()));
        json.addProperty("server_lan", Ipv4Endpoint.format(info.addresses().lan()));
        info.status().ifPresent(status -> json.add("status", JsonParser.parseString(status)));
        return json.toString();
    }

    /** 必須のアドレスを読む. */
    private static InetSocketAddress readEndpoint(JsonObject json, String key) {
        return Ipv4Endpoint.parse(json.get(key).getAsString()).orElseThrow();
    }

    /** 一覧の表示に使う情報を読む. オブジェクトでなければ無いものとする. */
    private static Optional<String> readStatus(JsonObject json) {
        return Optional.ofNullable(json.get("status"))
                .filter(JsonElement::isJsonObject)
                .map(JsonElement::toString);
    }
}
