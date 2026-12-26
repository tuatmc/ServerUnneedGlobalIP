package dev.sugawa.serverunneedglobalip.minecraft.client;

import dev.sugawa.serverunneedglobalip.core.client.SugClient;
import dev.sugawa.serverunneedglobalip.core.config.ConfigProvider;
import dev.sugawa.serverunneedglobalip.core.config.ConfigType;
import dev.sugawa.serverunneedglobalip.minecraft.config.ConfigFileException;
import dev.sugawa.serverunneedglobalip.minecraft.config.DefaultConfigProvider;
import dev.sugawa.serverunneedglobalip.minecraft.config.TomlConfigProvider;
import java.nio.file.Path;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/** The single {@link SugClient} used by the Minecraft screens. */
public final class SugClientHolder {
    /** Logger named after the mod ID. */
    private static final Logger LOGGER = LogManager.getLogger("serverunneedglobalip");

    /** Client created at startup. */
    private static volatile SugClient client;

    private SugClientHolder() {}

    /**
     * Reads the config and makes it possible to connect to servers that have this mod. Call only
     * once, from the mod entry point. The client is not closed because it is used until Minecraft
     * exits.
     */
    public static void initialize(Path configDirectory) {
        client = new SugClient(loadConfig(configDirectory));
    }

    /** Returns the client. */
    static SugClient get() {
        return client;
    }

    /** Reads the config file. If it cannot be read, keeps the file and uses the default values. */
    private static ConfigProvider loadConfig(Path configDirectory) {
        try {
            return TomlConfigProvider.load(configDirectory, ConfigType.COMMON);
        } catch (ConfigFileException e) {
            LOGGER.error("Could not read the config file. Using the default values", e);
            return new DefaultConfigProvider();
        }
    }
}
