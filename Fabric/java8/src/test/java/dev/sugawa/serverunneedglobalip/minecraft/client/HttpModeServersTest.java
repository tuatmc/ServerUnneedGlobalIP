package dev.sugawa.serverunneedglobalip.minecraft.client;

import static org.junit.jupiter.api.Assertions.assertEquals;

import dev.sugawa.serverunneedglobalip.core.client.TargetServer;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class HttpModeServersTest {
    @BeforeEach
    void rememberServer() {
        HttpModeServers.remember(new TargetServer("sug.example.com", Optional.empty()));
    }

    @ParameterizedTest
    @CsvSource({
        "sug.example.com, true",
        "SUG.example.com, true",
        "sug.example.com:25570, false",
    })
    void treatsEntryWithPortAsNormalServer(String entry, boolean expected) {
        assertEquals(expected, HttpModeServers.contains(entry));
    }

    @ParameterizedTest
    @CsvSource({
        "sug.example.com, sug.example.com, true",
        "sug.example.com, normal.example.com, false",
        "127.0.0.1, sug.example.com, false",
    })
    void needsSugServerAsDestinationAndEntry(String destination, String entry, boolean expected) {
        assertEquals(expected, HttpModeServers.contains(destination, entry));
    }
}
