package dev.sugawa.serverunneedglobalip.core.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import org.junit.jupiter.api.Test;

class HttpServerAddressTest {
    @Test
    void triesHttpOnlyForHostNamesWithoutPort() {
        for (String address :
                Arrays.asList("abc.trycloudflare.com", "x-1.ngrok-free.app", "a.b.")) {
            assertTrue(SugClient.mayBeHttpServer(address), address);
        }
        for (String address :
                Arrays.asList(
                        "example.com:25565",
                        "203.0.113.1",
                        "localhost",
                        "[::1]",
                        "a..b",
                        "-a.com",
                        "a.com/x",
                        "user@a.com",
                        "")) {
            assertFalse(SugClient.mayBeHttpServer(address), address);
        }
    }

    @Test
    void normalizesHostName() {
        assertEquals("abc.gh.srv.us", HttpServerAddress.host("ABC.GH.srv.us."));
    }
}
