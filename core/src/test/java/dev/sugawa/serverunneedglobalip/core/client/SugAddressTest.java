package dev.sugawa.serverunneedglobalip.core.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.sugawa.serverunneedglobalip.core.SugException;
import java.util.List;
import org.junit.jupiter.api.Test;

class SugAddressTest {
    @Test
    void readsTopicOnlyFromSugAddress() throws SugException {
        for (String host : List.of("My_Topic-1.sug", "My_Topic-1.SUG", "My_Topic-1.sug.")) {
            assertTrue(SugClient.isSugAddress(host));
            assertEquals("My_Topic-1", SugAddress.topic(host));
        }
        for (String host : List.of("", ".sug", "sug", "topicsug", "topic.sug.example.com")) {
            assertFalse(SugClient.isSugAddress(host));
        }
        for (String host : List.of("a.b.sug", "a/json?x.sug", "a".repeat(44) + ".sug")) {
            assertThrows(InvalidSugAddressException.class, () -> SugAddress.topic(host));
        }
    }

    @Test
    void triesHttpOnlyForHostNamesWithoutPort() {
        for (String address : List.of("abc.trycloudflare.com", "x-1.ngrok-free.app", "a.b.")) {
            assertTrue(SugClient.mayBeHttpServer(address), address);
        }
        for (String address :
                List.of(
                        "example.com:25565",
                        "203.0.113.1",
                        "localhost",
                        "topic.sug",
                        "[::1]",
                        "a..b",
                        "-a.com",
                        "a.com/x",
                        "user@a.com",
                        "")) {
            assertFalse(SugClient.mayBeHttpServer(address), address);
        }
    }
}
