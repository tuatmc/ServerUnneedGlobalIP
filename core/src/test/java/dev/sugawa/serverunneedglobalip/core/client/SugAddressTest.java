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
}
