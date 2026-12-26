package dev.sugawa.serverunneedglobalip.neoforge;

import com.electronwill.nightconfig.core.file.CommentedFileConfig;
import com.electronwill.nightconfig.core.file.FileNotFoundAction;
import com.electronwill.nightconfig.core.io.ParsingException;
import com.electronwill.nightconfig.core.io.WritingException;
import com.electronwill.nightconfig.core.io.WritingMode;
import com.electronwill.nightconfig.toml.TomlFormat;
import dev.sugawa.serverunneedglobalip.core.SugException;
import dev.sugawa.serverunneedglobalip.minecraft.config.ConfigBackup;
import dev.sugawa.serverunneedglobalip.minecraft.config.ConfigFileFailure;
import java.nio.file.Files;
import java.nio.file.Path;
import net.neoforged.neoforge.common.ModConfigSpec;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Writes values to the config file without going through the config management of NeoForge. */
final class NeoForgeConfigFile {
    /** Logger for warnings. */
    private static final Logger LOGGER = LoggerFactory.getLogger(NeoForgeConfigFile.class);

    /**
     * Overwrites the file, because replacing it would reset the permissions to the umask and could
     * let other users read it.
     */
    private static final WritingMode KEEP_PERMISSIONS = WritingMode.REPLACE;

    private NeoForgeConfigFile() {}

    /**
     * Reads the file again and writes the value of the item. Keeps the other items, comments, order
     * and permissions.
     *
     * @param file TOML file
     * @param name item name
     * @param value value to write
     * @throws SugException if the file cannot be read as TOML or cannot be written
     */
    static void save(Path file, String name, Object value) throws SugException {
        try (CommentedFileConfig config = open(file)) {
            load(config);
            config.set(name, value);
            config.save();
        } catch (WritingException e) {
            throw new SugException(
                    file + " could not be written: " + ConfigFileFailure.reasonOf(e), e);
        }
    }

    /**
     * Corrects missing items and other problems before NeoForge does, and writes the file with its
     * permissions kept. The original file is kept as .bak. When NeoForge corrects a file, it
     * replaces the file, which resets the permissions to the umask. If the file cannot be written,
     * logs a warning and leaves it to NeoForge.
     *
     * @param spec definition of the items
     * @param file TOML file
     * @throws SugException if the file cannot be read as TOML
     */
    static void correct(ModConfigSpec spec, Path file) throws SugException {
        if (Files.notExists(file)) {
            return;
        }
        try (CommentedFileConfig config = open(file)) {
            load(config);
            if (!spec.isCorrect(config)) {
                ConfigBackup.backUp(file);
                spec.correct(config);
                config.save();
            }
        } catch (WritingException e) {
            LOGGER.warn(
                    "{} could not be written: {}. NeoForge will fix it",
                    file,
                    ConfigFileFailure.reasonOf(e));
        }
    }

    /** Reads the file. A file that cannot be read is not changed. */
    private static void load(CommentedFileConfig config) throws SugException {
        try {
            config.load();
        } catch (ParsingException e) {
            throw new SugException(
                    config.getNioPath()
                            + " could not be read as TOML (UTF-8 without BOM): "
                            + ConfigFileFailure.reasonOf(e),
                    e);
        }
    }

    /** Creates a Config without watching or autosave. */
    private static CommentedFileConfig open(Path file) {
        return CommentedFileConfig.builder(file, TomlFormat.instance())
                .sync()
                .preserveInsertionOrder()
                .writingMode(KEEP_PERMISSIONS)
                .onFileNotFound(FileNotFoundAction.READ_NOTHING)
                .build();
    }
}
