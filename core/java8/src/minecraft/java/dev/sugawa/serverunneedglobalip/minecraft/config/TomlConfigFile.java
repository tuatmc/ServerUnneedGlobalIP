package dev.sugawa.serverunneedglobalip.minecraft.config;

import com.electronwill.nightconfig.core.CommentedConfig;
import com.electronwill.nightconfig.core.Config;
import com.electronwill.nightconfig.core.file.CommentedFileConfig;
import com.electronwill.nightconfig.core.file.FileNotFoundAction;
import com.electronwill.nightconfig.core.io.ParsingException;
import com.electronwill.nightconfig.core.io.WritingException;
import com.electronwill.nightconfig.core.io.WritingMode;
import com.electronwill.nightconfig.toml.TomlFormat;
import dev.sugawa.serverunneedglobalip.core.LogText;
import dev.sugawa.serverunneedglobalip.core.SugException;
import dev.sugawa.serverunneedglobalip.core.config.ConfigItem;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * Values of one TOML file. On load, adds missing items with their default values and writes them
 * back.
 */
final class TomlConfigFile {
    /** Logger for warnings. */
    private static final Logger LOGGER = LogManager.getLogger(TomlConfigFile.class);

    /** Night Config adds no space at the start of a comment, so one is added for readability. */
    private static final String COMMENT_PREFIX = " ";

    /**
     * Overwrites the file when writing, because replacing it would reset the permissions to the
     * umask and could let other users read it.
     */
    private static final WritingMode KEEP_PERMISSIONS = WritingMode.REPLACE;

    /** TOML file. */
    private final Path file;

    /** Map from item name to value. */
    private final Map<String, Object> values;

    private TomlConfigFile(Path file, Map<String, Object> values) {
        this.file = file;
        this.values = values;
    }

    /**
     * Reads the file and adds missing items with a description comment. Keeps the other content and
     * the permissions, and the original file as .bak. If the file does not exist, creates it with
     * the default values.
     *
     * @param file TOML file
     * @param items config items that the file holds
     * @return values read
     * @throws ConfigFileException if the file cannot be read. The file is not changed
     */
    static TomlConfigFile load(Path file, List<ConfigItem<?>> items) throws ConfigFileException {
        try (CommentedFileConfig config = open(file)) {
            read(config, file);
            if (addMissing(config, items)) {
                if (Files.exists(file)) {
                    ConfigBackup.backUp(file);
                }
                write(config, file);
            }
            return new TomlConfigFile(file, copyValues(config));
        }
    }

    /**
     * Returns the value of the item.
     *
     * @param name item name
     * @return value, or null if absent
     */
    Object get(String name) {
        return values.get(name);
    }

    /**
     * Reads the file again and writes the value of the item. Keeps the other items, comments, order
     * and permissions. The loaded values do not change.
     *
     * @param name item name
     * @param value value to write
     * @throws SugException if the file cannot be read or written
     */
    void save(String name, Object value) throws SugException {
        try (CommentedFileConfig config = open(file)) {
            read(config, file);
            config.set(name, value);
            config.save();
        } catch (WritingException e) {
            throw new SugException(
                    file + " could not be written: " + ConfigFileFailure.reasonOf(e), e);
        }
    }

    /** Extracts the item names and values. */
    private static Map<String, Object> copyValues(CommentedConfig config) {
        Map<String, Object> values = new HashMap<>();
        for (Config.Entry entry : config.entrySet()) {
            values.put(entry.getKey(), entry.getValue());
        }
        return values;
    }

    /** Creates a Config that treats a missing file as empty. */
    private static CommentedFileConfig open(Path file) {
        return CommentedFileConfig.builder(file, TomlFormat.instance())
                .sync()
                .preserveInsertionOrder()
                .writingMode(KEEP_PERMISSIONS)
                .onFileNotFound(FileNotFoundAction.READ_NOTHING)
                .build();
    }

    /** Reads the file. */
    private static void read(CommentedFileConfig config, Path file) throws ConfigFileException {
        requireUtf8(file);
        try {
            config.load();
        } catch (ParsingException | WritingException e) {
            throw new ConfigFileException(file, ConfigFileFailure.reasonOf(e), e);
        }
    }

    /** Night Config before 3.7.2 replaces characters that are not UTF-8, and would write them. */
    private static void requireUtf8(Path file) throws ConfigFileException {
        if (Files.notExists(file)) {
            return;
        }
        try {
            StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(Files.readAllBytes(file)));
        } catch (CharacterCodingException e) {
            throw new ConfigFileException(file, "the file is not UTF-8", e);
        } catch (IOException e) {
            throw new ConfigFileException(file, e.toString(), e);
        }
    }

    /** Adds missing items with their default values. */
    private static boolean addMissing(CommentedConfig config, List<ConfigItem<?>> items) {
        boolean added = false;
        for (ConfigItem<?> item : items) {
            if (!config.contains(item.name())) {
                config.set(item.name(), item.defaultValue());
                config.setComment(item.name(), COMMENT_PREFIX + item.description());
                added = true;
            }
        }
        return added;
    }

    /** Writes the file. If it cannot be written, logs a warning and continues. */
    private static void write(CommentedFileConfig config, Path file) {
        try {
            Files.createDirectories(file.toAbsolutePath().getParent());
            config.save();
        } catch (IOException | WritingException e) {
            LOGGER.warn(
                    LogText.of(file)
                            + " could not be written: "
                            + LogText.of(e.getMessage())
                            + ". Continuing with the values read and the defaults.");
        }
    }
}
