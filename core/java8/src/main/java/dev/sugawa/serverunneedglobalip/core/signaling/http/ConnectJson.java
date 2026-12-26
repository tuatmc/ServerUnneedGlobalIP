package dev.sugawa.serverunneedglobalip.core.signaling.http;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.sugawa.serverunneedglobalip.core.signaling.Ipv4Endpoint;
import java.net.InetSocketAddress;
import java.util.Optional;

/**
 * Body of {@code POST /connect}. The request has {@code client_ip} and {@code client_port}, and the
 * response has {@code server_ip} and {@code server_port}.
 */
final class ConnectJson {
    /** Client address sent in the request. */
    static final String CLIENT = "client";

    /** Server address returned in the response. */
    static final String SERVER = "server";

    private ConnectJson() {}

    /** Converts the address to JSON, with the port also as a string. */
    static String write(String role, InetSocketAddress address) {
        JsonObject json = new JsonObject();
        json.addProperty(role + "_ip", address.getAddress().getHostAddress());
        json.addProperty(role + "_port", Integer.toString(address.getPort()));
        return json.toString();
    }

    /** Reads the address. The port may be a number. Returns empty if it cannot be read. */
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
