package dev.sugawa.serverunneedglobalip.core.signaling;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.net.InetSocketAddress;
import org.junit.jupiter.api.Test;

class ServerInfoJsonTest {
    private static final InetSocketAddress SERVER = new InetSocketAddress("203.0.113.10", 8080);

    @Test
    void requiresOnlyAddresses() throws SignalingException {
        String addresses = "\"server\":\"203.0.113.10:8080\",\"server_lan\":\"203.0.113.10:8080\"";

        assertEquals(
                new ServerInfo(SERVER, SERVER, "", new GameVersion("", 0)),
                ServerInfoJson.decode("{" + addresses + ",\"unknown\":[1]}"));
        for (String body :
                new String[] {
                    "",
                    "[]",
                    "{\"server\":\"203.0.113.10:8080\"}",
                    "{" + addresses.replace("203", "a") + "}"
                }) {
            assertThrows(SignalingException.class, () -> ServerInfoJson.decode(body));
        }
    }
}
