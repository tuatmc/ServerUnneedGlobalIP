package dev.sugawa.serverunneedglobalip.core.signaling.http;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.sugawa.serverunneedglobalip.core.signaling.Ipv4Endpoint;
import java.net.InetSocketAddress;
import java.util.Optional;

/**
 * {@code POST /connect}の本文. 要求は{@code client_ip}と{@code client_port}, 応答は{@code server_ip}と{@code
 * server_port}.
 */
final class ConnectJson {
    /** 要求で送るクライアントのアドレス. */
    static final String CLIENT = "client";

    /** 応答で返すサーバのアドレス. */
    static final String SERVER = "server";

    private ConnectJson() {}

    /** アドレスを, ポートも文字列にしたJSONにする. */
    static String write(String role, InetSocketAddress address) {
        JsonObject json = new JsonObject();
        json.addProperty(role + "_ip", address.getAddress().getHostAddress());
        json.addProperty(role + "_port", Integer.toString(address.getPort()));
        return json.toString();
    }

    /** アドレスを読む. ポートは数値でもよい. 読めなければ空. */
    static Optional<InetSocketAddress> read(String role, String body) {
        try {
            JsonObject json = JsonParser.parseString(body).getAsJsonObject();
            String ip = json.get(role + "_ip").getAsString();
            String port = json.get(role + "_port").getAsString();
            return Ipv4Endpoint.parse(ip + ":" + port);
        } catch (RuntimeException e) {
            return Optional.empty();
        }
    }
}
