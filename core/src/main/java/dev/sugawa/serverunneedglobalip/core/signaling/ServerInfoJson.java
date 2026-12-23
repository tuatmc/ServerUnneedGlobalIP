package dev.sugawa.serverunneedglobalip.core.signaling;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.net.InetSocketAddress;
import java.util.Optional;

/** Conversion of the serverinfo body. */
public final class ServerInfoJson {
    private ServerInfoJson() {}

    /** Reads the body. JSON that is nested too deeply is also treated as unreadable. */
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

    /** Encodes the info as a body. */
    public static String encode(ServerInfo info) {
        JsonObject json = new JsonObject();
        json.addProperty("server", Ipv4Endpoint.format(info.addresses().global()));
        json.addProperty("server_lan", Ipv4Endpoint.format(info.addresses().lan()));
        info.status().ifPresent(status -> json.add("status", JsonParser.parseString(status)));
        return json.toString();
    }

    /** Reads a required address. */
    private static InetSocketAddress readEndpoint(JsonObject json, String key) {
        return Ipv4Endpoint.parse(json.get(key).getAsString()).orElseThrow();
    }

    /**
     * Reads the information used for the server list display. Treated as absent if it is not an
     * object.
     */
    private static Optional<String> readStatus(JsonObject json) {
        return Optional.ofNullable(json.get("status"))
                .filter(JsonElement::isJsonObject)
                .map(JsonElement::toString);
    }
}
