package dev.sugawa.serverunneedglobalip.core.signaling;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import dev.sugawa.serverunneedglobalip.core.TestData;
import java.net.InetSocketAddress;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class ServerInfoJsonTest {
    private static final InetSocketAddress SERVER = new InetSocketAddress("203.0.113.10", 8080);
    private static final String ADDRESSES =
            "\"server\":\"203.0.113.10:8080\",\"server_lan\":\"203.0.113.10:8080\"";

    @Test
    void requiresOnlyAddresses() throws SignalingException {
        ServerInfo withoutStatus =
                new ServerInfo(new ServerAddresses(SERVER, SERVER), Optional.empty());
        for (String status : new String[] {"null", "\"text\"", "[1]"}) {
            ServerInfo decoded =
                    ServerInfoJson.decode("{" + ADDRESSES + ",\"status\":" + status + "}");
            assertEquals(ServerInfoJson.encode(withoutStatus), ServerInfoJson.encode(decoded));
        }
        String tooDeep = TestData.repeat("[", 50_000) + TestData.repeat("]", 50_000);
        for (String body :
                new String[] {
                    "",
                    "[]",
                    "{\"server\":\"203.0.113.10:8080\"}",
                    "{" + ADDRESSES.replace("203", "a") + "}",
                    "{" + ADDRESSES + ",\"status\":{\"a\":" + tooDeep + "}}"
                }) {
            assertThrows(SignalingException.class, () -> ServerInfoJson.decode(body));
        }
    }

    @Test
    void keepsStatusUnchanged() throws SignalingException {
        String status =
                "{\"description\":\"§aようこそ\\n\\\"建築\\\"\",\"forgeData\":{\"d\":\"\\u0000\\u001f翿\"},"
                        + "\"players\":{\"max\":20,\"online\":1},\"unknown\":[1.50,null]}";
        ServerInfo info = new ServerInfo(new ServerAddresses(SERVER, SERVER), Optional.of(status));

        ServerInfo decoded = ServerInfoJson.decode(ServerInfoJson.encode(info));
        assertEquals(Optional.of(status), decoded.status());
        assertEquals(ServerInfoJson.encode(info), ServerInfoJson.encode(decoded));
    }
}
