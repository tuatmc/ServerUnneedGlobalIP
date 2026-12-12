package dev.sugawa.serverunneedglobalip.core.signaling.ntfy;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.sugawa.serverunneedglobalip.core.signaling.GameVersion;
import dev.sugawa.serverunneedglobalip.core.signaling.ServerInfo;
import dev.sugawa.serverunneedglobalip.core.signaling.SignalingException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

class ServerInfoJsonTest {
    private static final InetSocketAddress SERVER = new InetSocketAddress("203.0.113.10", 8080);

    @Test
    void shortensLongMotdWithoutBreakingCharacters() throws SignalingException {
        for (int shift = 0; shift < 12; shift++) {
            String motd = "x".repeat(shift) + "§a😀\"\n".repeat(1000);
            String body =
                    ServerInfoJson.encode(
                            new ServerInfo(SERVER, SERVER, motd, new GameVersion("26.3", 777)));
            String shortened = ServerInfoJson.decode(body).motd();
            int bytes = body.getBytes(StandardCharsets.UTF_8).length;

            assertTrue(bytes <= 4095 && bytes > 4085, "bytes=" + bytes);
            assertTrue(motd.startsWith(shortened));
            assertFalse(shortened.endsWith("§"));
            assertFalse(Character.isHighSurrogate(shortened.charAt(shortened.length() - 1)));
        }
    }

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
