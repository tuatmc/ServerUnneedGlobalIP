package dev.sugawa.serverunneedglobalip.neoforge;

import com.electronwill.nightconfig.core.file.FileWatcher;
import com.electronwill.nightconfig.core.io.ParsingException;
import com.electronwill.nightconfig.toml.TomlParser;
import dev.sugawa.serverunneedglobalip.core.SugException;
import dev.sugawa.serverunneedglobalip.core.config.ConfigItem;
import dev.sugawa.serverunneedglobalip.core.config.ConfigProvider;
import dev.sugawa.serverunneedglobalip.core.config.ConfigType;
import dev.sugawa.serverunneedglobalip.minecraft.config.ConfigFileFailure;
import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * ConfigProvider that returns values read with the standard NeoForge config. Uses the values from
 * the time of reading, even if the server that the player joins changes the values on the NeoForge
 * side.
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
     * Reads the TOML files of the config types from the config directory. NeoForge creates missing
     * files, and this mod fills in missing items first.
     *
     * @param container this mod
     * @param types config types to read: COMMON and SERVER on the server, COMMON on the client
     * @return ConfigProvider that returns the values read
     * @throws SugException if a file cannot be read as TOML. The file is not changed
     */
    public static NeoForgeConfigProvider load(ModContainer container, ConfigType... types)
            throws SugException {
        NeoForgeConfigProvider provider = new NeoForgeConfigProvider();
        for (ConfigType type : types) {
            provider.read(container, type);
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
     * Writes the value of the item to the file of its config type. The loaded values do not change.
     *
     * @param item config item
     * @param value value to write
     * @param <T> type in the file
     * @throws SugException if the file cannot be read as TOML or cannot be written
     */
    @Override
    public <T> void save(ConfigItem<T> item, T value) throws SugException {
        Path file = FMLPaths.CONFIGDIR.get().resolve(fileName(SugMod.MOD_ID, item.type()));
        NeoForgeConfigFile.save(file, item.name(), value);
    }

    /**
     * Reads one file. Prevents NeoForge from recreating a file that cannot be read or was edited at
     * runtime. Keeps the permissions when filling in items.
     */
    private void read(ModContainer container, ConfigType type) throws SugException {
        String name = fileName(container.getModId(), type);
        Path file = FMLPaths.CONFIGDIR.get().resolve(name);
        checkReadable(file);

        Map<ConfigItem<?>, ModConfigSpec.ConfigValue<?>> defined = new HashMap<>();
        ModConfigSpec spec = define(type, defined);
        NeoForgeConfigFile.correct(spec, file);
        // The server type of NeoForge is not used because it sends values such as the LAN IP to
        // players
        container.registerConfig(ModConfig.Type.STARTUP, spec, name);
        // removeWatch may also stop watching files of other mods in the same directory
        FileWatcher.defaultInstance().setWatch(file, () -> {});
        defined.forEach((item, value) -> values.put(item, value.get()));
    }

    /** Checks that the file can be read as TOML, if it exists. */
    private static void checkReadable(Path file) throws SugException {
        if (Files.notExists(file)) {
            return;
        }
        try (Reader reader = Files.newBufferedReader(file)) {
            new TomlParser().parse(reader);
        } catch (IOException | ParsingException e) {
            throw new SugException(
                    file
                            + " could not be read as TOML (UTF-8 without BOM): "
                            + ConfigFileFailure.reasonOf(e),
                    e);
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

    /** Returns the same file name as for Fabric. */
    private static String fileName(String modId, ConfigType type) {
        return modId + "-" + type.name().toLowerCase(Locale.ROOT) + ".toml";
    }
}
