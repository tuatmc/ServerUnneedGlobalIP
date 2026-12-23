package dev.sugawa.serverunneedglobalip.core.client;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.Duration;
import org.junit.jupiter.api.Test;

class ClientConnectionTest {
    @Test
    void waitsForTheLongerResponseTimeout() {
        assertEquals(
                Duration.ofSeconds(30), ClientConnection.responseTimeout(Duration.ofSeconds(5)));
        assertEquals(
                Duration.ofSeconds(70), ClientConnection.responseTimeout(Duration.ofSeconds(60)));
    }
}
