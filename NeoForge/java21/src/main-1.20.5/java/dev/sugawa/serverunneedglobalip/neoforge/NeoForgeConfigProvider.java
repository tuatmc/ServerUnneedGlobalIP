package dev.sugawa.serverunneedglobalip.neoforge;

import com.electronwill.nightconfig.core.file.CommentedFileConfig;
import dev.sugawa.serverunneedglobalip.core.SugException;
import dev.sugawa.serverunneedglobalip.core.config.ConfigItem;
import dev.sugawa.serverunneedglobalip.core.config.ConfigProvider;
import dev.sugawa.serverunneedglobalip.core.config.ConfigType;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * ConfigProvider that returns values read with the standard NeoForge config definition. It is not
 * registered with NeoForge, so edits at runtime cause no reload or write-back, and the server that
 * the player joins cannot overwrite the values.
 */
public final class NeoForgeConfigProvider implements ConfigProvider {
    /** Makes the file look the same as the one created by the Fabric jar. */
    private static final String COMMENT_PREFIX = " ";

    /** Values read. */
    private final Map<ConfigItem<?>, Object> values = new HashMap<>();

    private NeoForgeConfigProvider() {}

    /** Uses the default value for every item without reading any file. */
    public static NeoForgeConfigProvider defaults() {
        return new NeoForgeConfigProvider();
    }

    /**
     * Reads the TOML files of the config types from the config directory. ModConfigSpec fills in
     * missing files and items.
     *
     * @param types config types to read: COMMON and SERVER on the server, COMMON on the client
     * @return ConfigProvider that returns the values read
     * @throws SugException if a file cannot be read as TOML. The file is not changed
     */
    public static NeoForgeConfigProvider load(ConfigType... types) throws SugException {
        NeoForgeConfigProvider provider = new NeoForgeConfigProvider();
        for (ConfigType type : types) {
            provider.read(type);
        }
        return provider;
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
        return (T) values.get(item);
    }

    /**
     * Writes the value of the item to the file of its config type.
     *
     * @param item config item
     * @param value value to write
     * @param <T> type in the file
     * @throws SugException if the file cannot be read as TOML or cannot be written
     */
    @Override
    public <T> void save(ConfigItem<T> item, T value) throws SugException {
        NeoForgeConfigFile.save(fileOf(item.type()), item.name(), value);
    }

    /** Reads one file and extracts the values. */
    private void read(ConfigType type) throws SugException {
        Path file = fileOf(type);
        Map<ConfigItem<?>, ModConfigSpec.ConfigValue<?>> defined = new HashMap<>();
        ModConfigSpec spec = define(type, defined);
        try (CommentedFileConfig config = NeoForgeConfigFile.read(file)) {
            NeoForgeConfigFile.correct(spec, config);
            defined.forEach((item, value) -> values.put(item, value.get()));
        }
    }

    /** Defines the items of the config type with their default values and descriptions. */
    private static ModConfigSpec define(
            ConfigType type, Map<ConfigItem<?>, ModConfigSpec.ConfigValue<?>> defined) {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
        ConfigItem.all().stream()
                .filter(item -> item.type() == type)
                .forEach(item -> defined.put(item, define(builder, item)));
        return builder.build();
    }

    /**
     * Defines one item. A value of the wrong type is passed to core, so that it becomes an error
     * with the item name instead of being silently corrected by NeoForge.
     */
    private static ModConfigSpec.ConfigValue<?> define(
            ModConfigSpec.Builder builder, ConfigItem<?> item) {
        return builder.comment(COMMENT_PREFIX + item.description())
                .define(item.name(), item.defaultValue(), Objects::nonNull);
    }

    /** Returns the file of the config type in the config directory. */
    private static Path fileOf(ConfigType type) {
        return FMLPaths.CONFIGDIR.get().resolve(fileName(type));
    }

    /** Returns the same file name as for Fabric. */
    private static String fileName(ConfigType type) {
        return SugMod.MOD_ID + "-" + type.name().toLowerCase(Locale.ROOT) + ".toml";
    }
}
