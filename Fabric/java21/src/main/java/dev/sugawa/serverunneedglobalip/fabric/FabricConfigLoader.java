package dev.sugawa.serverunneedglobalip.fabric;

import dev.sugawa.serverunneedglobalip.core.config.ConfigType;
import dev.sugawa.serverunneedglobalip.fabric.config.ConfigFileException;
import dev.sugawa.serverunneedglobalip.fabric.config.TomlConfigProvider;
import net.fabricmc.loader.api.FabricLoader;

/** Reads TOML files from the Fabric config directory. */
public final class FabricConfigLoader {
    private FabricConfigLoader() {}

    /**
     * Reads the TOML files of the config types.
     *
     * @param types config types to read: COMMON and SERVER on the server, COMMON on the client
     * @return ConfigProvider that returns the values read
     * @throws ConfigFileException if a file cannot be read
     */
    public static TomlConfigProvider load(ConfigType... types) throws ConfigFileException {
        return TomlConfigProvider.load(
                FabricLoader.getInstance().getConfigDir(), SugMod.MOD_ID, types);
    }
}
