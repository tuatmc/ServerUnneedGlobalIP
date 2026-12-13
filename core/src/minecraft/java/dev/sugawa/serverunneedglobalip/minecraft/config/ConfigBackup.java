package dev.sugawa.serverunneedglobalip.minecraft.config;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Forge系の標準と同じ名前で設定ファイルを残す. Modが先に項目を補うと標準のバックアップは動かず, 標準のものはprivateで呼べないため. */
public final class ConfigBackup {
    /** 警告の出力先. */
    private static final Logger LOGGER = LoggerFactory.getLogger(ConfigBackup.class);

    /** 残す数. Forge系の標準と同じ. */
    private static final int MAX_BACKUPS = 5;

    private ConfigBackup() {}

    /**
     * {@code <名前>-1.toml.bak} に写し, 古いものは番号を1つずらす. 残せなければ警告を出して続ける.
     *
     * @param file 設定ファイル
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
            LOGGER.warn("Failed to back up config file {}: {}", file, e.toString());
        }
    }

    /** 番号を1つずらし, 最も古いものを消す. */
    private static void shiftOldBackups(Path file) throws IOException {
        Files.deleteIfExists(backupOf(file, MAX_BACKUPS));
        for (int number = MAX_BACKUPS - 1; number >= 1; number--) {
            Path backup = backupOf(file, number);
            if (Files.exists(backup)) {
                Files.move(backup, backupOf(file, number + 1));
            }
        }
    }

    /** {@code <名前>-<番号>.toml.bak} を返す. */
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
