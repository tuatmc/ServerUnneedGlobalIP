package dev.sugawa.serverunneedglobalip.minecraft.config;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.IOException;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ConfigEncodingTest {
    private static final String COMMENT = "# 日本語\n";

    @TempDir Path directory;

    @Test
    void rejectsFileThatIsNotUtf8() throws IOException {
        Path file = directory.resolve("server.toml");
        Files.writeString(file, COMMENT, Charset.forName("Shift_JIS"));

        CharacterCodingException e =
                assertThrows(
                        CharacterCodingException.class, () -> ConfigEncoding.requireUtf8(file));

        assertEquals("the file is not UTF-8", ConfigFileFailure.reasonOf(e));
    }

    @Test
    void acceptsUtf8AndMissingFile() throws IOException {
        Path file = Files.writeString(directory.resolve("server.toml"), COMMENT);

        assertDoesNotThrow(() -> ConfigEncoding.requireUtf8(file));
        assertDoesNotThrow(() -> ConfigEncoding.requireUtf8(directory.resolve("missing.toml")));
    }
}
