package dev.sugawa.serverunneedglobalip.fabric.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.sugawa.serverunneedglobalip.core.config.ConfigItem;
import dev.sugawa.serverunneedglobalip.core.config.ConfigManager;
import dev.sugawa.serverunneedglobalip.core.config.ConfigType;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class TomlConfigProviderTest {
    private static final String MOD_ID = "testmod";

    @TempDir Path directory;

    private TomlConfigProvider loadServer() throws ConfigFileException {
        return TomlConfigProvider.load(
                directory, MOD_ID, ConfigType.CLIENT, ConfigType.COMMON, ConfigType.SERVER);
    }

    @Test
    void createsFilesWithDefaultsThatCoreAccepts() throws Exception {
        loadServer();

        assertTrue(Files.exists(directory.resolve("testmod-common.toml")));
        assertTrue(Files.exists(directory.resolve("testmod-server.toml")));
        assertFalse(Files.exists(directory.resolve("testmod-client.toml")));
        ConfigManager manager = new ConfigManager(loadServer());
        assertEquals(3, manager.common().helloCount());
        assertEquals(8080, manager.server().sugPort());
        String content = Files.readString(directory.resolve("testmod-common.toml"));
        assertTrue(content.contains("# " + ConfigItem.CHECK_TIMEOUT.description() + "\n"));
    }

    @Test
    void addsMissingItemsAndKeepsOtherContent() throws Exception {
        Path file = directory.resolve("testmod-common.toml");
        Files.writeString(
                file, "# keep me\nSTUN1 = \"example.com:3478\"\nUNKNOWN = 1\n\n# trailing\n");

        TomlConfigProvider provider = loadServer();

        assertEquals("example.com:3478", provider.get(ConfigItem.STUN1));
        String content = Files.readString(file);
        assertTrue(
                content.startsWith(
                        "# keep me\nSTUN1 = \"example.com:3478\"\nUNKNOWN = 1\n\n# trailing\n"));
        assertTrue(content.contains("UNKNOWN = 1"));
        assertTrue(content.contains("CHECK_TIMEOUT"));
        assertTrue(content.contains("# " + ConfigItem.CHECK_TIMEOUT.description()));
        assertFalse(content.contains(ConfigItem.STUN1.description()));
    }

    @Test
    void doesNotOverwriteBrokenFile() throws IOException {
        Path file = directory.resolve("testmod-common.toml");
        String broken = "STUN1 = \"unterminated\n";
        Files.writeString(file, broken);

        ConfigFileException e = assertThrows(ConfigFileException.class, this::loadServer);

        assertTrue(e.getMessage().contains("testmod-common.toml"));
        assertEquals(broken, Files.readString(file));
    }

    @Test
    void continuesWithDefaultsWhenFileCannotBeWritten() throws Exception {
        Path notDirectory = Files.writeString(directory.resolve("config"), "");

        TomlConfigProvider provider =
                TomlConfigProvider.load(notDirectory, MOD_ID, ConfigType.COMMON);

        assertEquals("stun.l.google.com:19302", provider.get(ConfigItem.STUN1));
    }
}
