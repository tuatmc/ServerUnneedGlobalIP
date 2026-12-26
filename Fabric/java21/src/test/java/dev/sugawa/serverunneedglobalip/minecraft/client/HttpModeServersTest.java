package dev.sugawa.serverunneedglobalip.minecraft.client;

import static org.junit.jupiter.api.Assertions.assertEquals;

import dev.sugawa.serverunneedglobalip.core.client.TargetServer;
import java.util.Optional;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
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
        "id@SUG.example.com, true",
        "sug.example.com:25570, false",
        "id@sug.example.com:25565, false",
    })
    void treatsEntryWithPortAsNormalServer(String entry, boolean expected) {
        assertEquals(expected, HttpModeServers.contains(entry));
        assertEquals(expected, HttpModeServers.contains(ServerAddress.parseString(entry), entry));
    }

    @ParameterizedTest
    @CsvSource({
        "sug.example.com:25565, normal.example.com:25570, true",
        "sug.example.com:25570, normal.example.com, false",
        "127.0.0.1:25565, sug.example.com, false",
    })
    void judgesByDestinationWhenItDiffersFromEntry(
            String destination, String entry, boolean expected) {
        assertEquals(
                expected, HttpModeServers.contains(ServerAddress.parseString(destination), entry));
    }
}
