package dev.sugawa.serverunneedglobalip.minecraft.config;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.sugawa.serverunneedglobalip.core.config.ConfigItem;
import dev.sugawa.serverunneedglobalip.core.config.ConfigManager;
import dev.sugawa.serverunneedglobalip.core.config.ConfigType;
import java.io.IOException;
import java.nio.charset.Charset;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermission;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.DisabledOnOs;
import org.junit.jupiter.api.condition.OS;
import org.junit.jupiter.api.io.TempDir;

class TomlConfigProviderTest {
    @TempDir Path directory;

    private TomlConfigProvider loadServer() throws ConfigFileException {
        return TomlConfigProvider.load(
                directory, ConfigType.CLIENT, ConfigType.COMMON, ConfigType.SERVER);
    }

    @Test
    void createsFilesWithDefaultsThatCoreAccepts() throws Exception {
        loadServer();

        assertTrue(Files.exists(directory.resolve("serverunneedglobalip-common.toml")));
        assertTrue(Files.exists(directory.resolve("serverunneedglobalip-server.toml")));
        assertFalse(Files.exists(directory.resolve("serverunneedglobalip-client.toml")));
        ConfigManager manager = new ConfigManager(loadServer());
        assertEquals(3, manager.common().helloCount());
        assertEquals(8080, manager.server().sugPort());
        String content = Files.readString(directory.resolve("serverunneedglobalip-common.toml"));
        assertTrue(content.contains("# " + ConfigItem.CHECK_TIMEOUT.description() + "\n"));
    }

    @Test
    void addsMissingItemsAndKeepsOtherContentAndBackup() throws Exception {
        Path file = directory.resolve("serverunneedglobalip-common.toml");
        String original = "# keep me\nSTUN1 = \"example.com:3478\"\nUNKNOWN = 1\n";
        Files.writeString(file, original);

        TomlConfigProvider provider = loadServer();

        assertEquals("example.com:3478", provider.get(ConfigItem.STUN1));
        String content = Files.readString(file);
        assertTrue(content.contains("# keep me"));
        assertTrue(content.contains("UNKNOWN = 1"));
        assertTrue(content.contains("CHECK_TIMEOUT"));
        assertTrue(content.contains("# " + ConfigItem.CHECK_TIMEOUT.description()));
        assertFalse(content.contains(ConfigItem.STUN1.description()));
        Path backup = directory.resolve("serverunneedglobalip-common-1.toml.bak");
        assertEquals(original, Files.readString(backup));
    }

    @Test
    @DisabledOnOs(OS.WINDOWS)
    void keepsPermissionsWhenAddingMissingItems() throws Exception {
        Path file = directory.resolve("serverunneedglobalip-server.toml");
        Files.writeString(file, "SERVER_IP = \"192.168.1.10\"\n");
        Set<PosixFilePermission> ownerOnly = PosixFilePermissions.fromString("rw-------");
        Files.setPosixFilePermissions(file, ownerOnly);

        loadServer();

        assertTrue(Files.readString(file).contains("SUG_PORT"));
        assertEquals(ownerOnly, Files.getPosixFilePermissions(file));
    }

    @Test
    @DisabledOnOs(OS.WINDOWS)
    void savesValueAndKeepsOtherContentAndPermissions() throws Exception {
        TomlConfigProvider provider = loadServer();
        Path file = directory.resolve("serverunneedglobalip-server.toml");
        String edited = "# keep me\n" + Files.readString(file) + "UNKNOWN = 1\n";
        Files.writeString(file, edited.replace("SUG_PORT = 8080", "SUG_PORT = 9000"));
        Set<PosixFilePermission> ownerOnly = PosixFilePermissions.fromString("rw-------");
        Files.setPosixFilePermissions(file, ownerOnly);
        String before = Files.readString(file);

        provider.save(ConfigItem.SERVER_IP, "192.168.1.10");

        assertEquals(
                before.replace("SERVER_IP = \"\"", "SERVER_IP = \"192.168.1.10\""),
                Files.readString(file));
        assertEquals(ownerOnly, Files.getPosixFilePermissions(file));
        assertEquals("192.168.1.10", new ConfigManager(loadServer()).server().serverIp());
    }

    @Test
    void doesNotOverwriteBrokenFile() throws IOException {
        Path file = directory.resolve("serverunneedglobalip-common.toml");
        String broken = "STUN1 = \"unterminated\n";
        Files.writeString(file, broken);

        ConfigFileException e = assertThrows(ConfigFileException.class, this::loadServer);

        assertTrue(e.getMessage().contains("serverunneedglobalip-common.toml"));
        assertEquals(broken, Files.readString(file));
    }

    @Test
    void doesNotOverwriteFileThatIsNotUtf8() throws IOException {
        Path file = directory.resolve("serverunneedglobalip-common.toml");
        byte[] shiftJis = "# 設定\nHELLO_COUNT = 3\n".getBytes(Charset.forName("Shift_JIS"));
        Files.write(file, shiftJis);

        ConfigFileException e = assertThrows(ConfigFileException.class, this::loadServer);

        assertTrue(e.getMessage().contains("the file is not UTF-8"));
        assertArrayEquals(shiftJis, Files.readAllBytes(file));
    }

    @Test
    void doesNotRevealPastedPrivateKey() throws IOException {
        String secret = "c2VjcmV0".repeat(8);
        Files.writeString(
                directory.resolve("serverunneedglobalip-server.toml"),
                "KEY = \"" + secret + "\n\"\n");

        ConfigFileException e = assertThrows(ConfigFileException.class, this::loadServer);

        assertFalse(e.getMessage().contains("c2VjcmV0"));
    }

    @Test
    @DisabledOnOs(OS.WINDOWS)
    void continuesWithDefaultsWhenFileCannotBeWritten() throws Exception {
        Path readOnly = Files.createDirectory(directory.resolve("config"));
        Files.setPosixFilePermissions(readOnly, PosixFilePermissions.fromString("r-xr-xr-x"));

        TomlConfigProvider provider = TomlConfigProvider.load(readOnly, ConfigType.COMMON);

        assertEquals("stun.l.google.com:19302", provider.get(ConfigItem.STUN1));
    }
}
