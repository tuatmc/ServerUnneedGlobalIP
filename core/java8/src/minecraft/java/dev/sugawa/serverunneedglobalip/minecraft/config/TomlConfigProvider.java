package dev.sugawa.serverunneedglobalip.minecraft.config;

import dev.sugawa.serverunneedglobalip.core.SugException;
import dev.sugawa.serverunneedglobalip.core.config.ConfigItem;
import dev.sugawa.serverunneedglobalip.core.config.ConfigProvider;
import dev.sugawa.serverunneedglobalip.core.config.ConfigType;
import java.nio.file.Path;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * ConfigProvider that returns values from one TOML file per config type. All loaders use it,
 * because Forge before 1.13 has no config definition for TOML files.
 */
public final class TomlConfigProvider implements ConfigProvider {
    /** Start of the file names. */
    private static final String MOD_ID = "serverunneedglobalip";

    /** Files of the loaded config types. */
    private final Map<ConfigType, TomlConfigFile> files;

    private TomlConfigProvider(Map<ConfigType, TomlConfigFile> files) {
        this.files = files;
    }

    /**
     * Reads the TOML files of the config types. Types without items are not read, and no file is
     * created for them.
     *
     * @param directory config directory
     * @param types config types to read
     * @return ConfigProvider that returns the values read
     * @throws ConfigFileException if a file cannot be read
     */
    public static TomlConfigProvider load(Path directory, ConfigType... types)
            throws ConfigFileException {
        Map<ConfigType, TomlConfigFile> files = new EnumMap<>(ConfigType.class);
        for (ConfigType type : types) {
            List<ConfigItem<?>> items = itemsOf(type);
            if (!items.isEmpty()) {
                Path file = directory.resolve(fileName(type));
                files.put(type, TomlConfigFile.load(file, items));
            }
        }
        return new TomlConfigProvider(files);
    }

    /**
     * Returns the value of the item.
     *
     * @param item config item
     * @param <T> type in the file
     * @return value in the file, or null if the config type was not loaded
     */
    @Override
    @SuppressWarnings("unchecked")
    public <T> T get(ConfigItem<T> item) {
        TomlConfigFile file = files.get(item.type());
        return file == null ? null : (T) file.get(item.name());
    }

    /**
     * Writes the value of the item to the file of its config type.
     *
     * @param item config item
     * @param value value to write
     * @param <T> type in the file
     * @throws SugException if the file cannot be read or written
     */
    @Override
    public <T> void save(ConfigItem<T> item, T value) throws SugException {
        files.get(item.type()).save(item.name(), value);
    }

    /** Returns the items of the config type. */
    private static List<ConfigItem<?>> itemsOf(ConfigType type) {
        return ConfigItem.all().stream()
                .filter(item -> item.type() == type)
                .collect(Collectors.toList());
    }

    /** Returns the same file name as in the jars for newer Minecraft versions. */
    private static String fileName(ConfigType type) {
        return MOD_ID + "-" + type.name().toLowerCase(Locale.ROOT) + ".toml";
    }
}
