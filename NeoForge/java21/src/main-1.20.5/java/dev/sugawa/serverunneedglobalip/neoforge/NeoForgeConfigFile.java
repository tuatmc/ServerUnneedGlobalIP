package dev.sugawa.serverunneedglobalip.neoforge;

import com.electronwill.nightconfig.core.file.CommentedFileConfig;
import com.electronwill.nightconfig.core.file.FileNotFoundAction;
import com.electronwill.nightconfig.core.io.ParsingException;
import com.electronwill.nightconfig.core.io.WritingException;
import com.electronwill.nightconfig.core.io.WritingMode;
import com.electronwill.nightconfig.toml.TomlFormat;
import dev.sugawa.serverunneedglobalip.core.SugException;
import dev.sugawa.serverunneedglobalip.minecraft.config.ConfigBackup;
import dev.sugawa.serverunneedglobalip.minecraft.config.ConfigEncoding;
import dev.sugawa.serverunneedglobalip.minecraft.config.ConfigFileFailure;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import net.neoforged.neoforge.common.ModConfigSpec;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Reads and completes config files. Files that cannot be read are not changed. */
final class NeoForgeConfigFile {
    /** Logger for warnings. */
    private static final Logger LOGGER = LoggerFactory.getLogger(NeoForgeConfigFile.class);

    /**
     * Overwrites the file when writing, because replacing it would reset the permissions to the
     * umask and could let other users read it.
     */
    private static final WritingMode KEEP_PERMISSIONS = WritingMode.REPLACE;

    private NeoForgeConfigFile() {}

    /**
     * Reads the file. A missing file is treated as empty.
     *
     * @param file TOML file
     * @return content read. The caller closes it
     * @throws SugException if the file cannot be read as TOML
     */
    static CommentedFileConfig read(Path file) throws SugException {
        return load(open(file));
    }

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
        try (CommentedFileConfig config = load(open(file))) {
            config.set(name, value);
            config.save();
        } catch (WritingException e) {
            throw new SugException(
                    file + " could not be written: " + ConfigFileFailure.reasonOf(e), e);
        }
    }

    /**
     * Corrects missing items and other problems with ModConfigSpec. If anything was corrected,
     * writes the file with its permissions kept. The original file is kept as .bak. If the file
     * cannot be written, logs a warning and continues.
     *
     * @param spec definition of the items
     * @param config content read
     */
    static void correct(ModConfigSpec spec, CommentedFileConfig config) {
        if (Files.exists(config.getNioPath()) && !spec.isCorrect(config)) {
            ConfigBackup.backUp(config.getNioPath());
        }
        try {
            spec.setConfig(config);
        } catch (WritingException e) {
            LOGGER.warn(
                    "{} could not be written: {}. Continuing with the values read and the defaults.",
                    config.getNioPath(),
                    ConfigFileFailure.reasonOf(e));
        }
    }

    /** Reads the file. Closes it if it cannot be read. */
    private static CommentedFileConfig load(CommentedFileConfig config) throws SugException {
        try {
            ConfigEncoding.requireUtf8(config.getNioPath());
            config.load();
            return config;
        } catch (IOException | ParsingException | WritingException e) {
            config.close();
            throw new SugException(
                    config.getNioPath()
                            + " could not be read as TOML (UTF-8 without BOM): "
                            + ConfigFileFailure.reasonOf(e),
                    e);
        }
    }

    /**
     * Creates a Config in the same format as the NeoForge default, without watching or autosave.
     */
    private static CommentedFileConfig open(Path file) {
        return CommentedFileConfig.builder(file, TomlFormat.instance())
                .sync()
                .preserveInsertionOrder()
                .writingMode(KEEP_PERMISSIONS)
                .onFileNotFound(FileNotFoundAction.READ_NOTHING)
                .build();
    }
}
