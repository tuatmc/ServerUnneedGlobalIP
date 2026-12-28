package dev.sugawa.serverunneedglobalip.minecraft.config;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Checks the encoding of config files. Night Config before 3.7.2 reads a file that is not UTF-8
 * without an error, and writing it back would destroy its comments.
 */
public final class ConfigEncoding {
    private ConfigEncoding() {}

    /**
     * Checks that the file is UTF-8. A missing file is accepted.
     *
     * @param file config file
     * @throws IOException if the file is not UTF-8 or cannot be read
     */
    public static void requireUtf8(Path file) throws IOException {
        if (Files.exists(file)) {
            Files.readString(file);
        }
    }
}
