package dev.sugawa.serverunneedglobalip.minecraft.config;

import dev.sugawa.serverunneedglobalip.core.LogText;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * Keeps config files under the same names as the standard backup of Forge and NeoForge. This mod
 * reads its files without them.
 */
public final class ConfigBackup {
    /** Logger for warnings. */
    private static final Logger LOGGER = LogManager.getLogger(ConfigBackup.class);

    /** Number of backups to keep. Same as the standard of Forge and NeoForge. */
    private static final int MAX_BACKUPS = 5;

    private ConfigBackup() {}

    /**
     * Copies the file to {@code <name>-1.toml.bak} and shifts the numbers of older backups by one.
     * If the backup fails, logs a warning and continues.
     *
     * @param file config file
     */
    public static void backUp(Path file) {
        try {
            shiftOldBackups(file);
            Files.copy(
                    file,
                    backupOf(file, 1),
                    StandardCopyOption.REPLACE_EXISTING,
                    StandardCopyOption.COPY_ATTRIBUTES);
        } catch (IOException e) {
            LOGGER.warn("Failed to back up config file " + LogText.of(file) + ": " + LogText.of(e));
        }
    }

    /** Shifts the numbers by one and deletes the oldest backup. */
    private static void shiftOldBackups(Path file) throws IOException {
        Files.deleteIfExists(backupOf(file, MAX_BACKUPS));
        for (int number = MAX_BACKUPS - 1; number >= 1; number--) {
            Path backup = backupOf(file, number);
            if (Files.exists(backup)) {
                Files.move(backup, backupOf(file, number + 1));
            }
        }
    }

    /** Returns {@code <name>-<number>.toml.bak}. */
    private static Path backupOf(Path file, int number) {
        String name = file.getFileName().toString();
        int dot = name.lastIndexOf('.');
        String backupName =
                dot < 0
                        ? name + "-" + number + ".bak"
                        : name.substring(0, dot) + "-" + number + name.substring(dot) + ".bak";
        return file.resolveSibling(backupName);
    }
}
