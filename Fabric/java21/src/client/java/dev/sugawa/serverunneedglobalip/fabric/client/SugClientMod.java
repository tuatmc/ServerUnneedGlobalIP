package dev.sugawa.serverunneedglobalip.fabric.client;

import dev.sugawa.serverunneedglobalip.core.client.SugClient;
import dev.sugawa.serverunneedglobalip.core.config.ConfigProvider;
import dev.sugawa.serverunneedglobalip.core.config.ConfigType;
import dev.sugawa.serverunneedglobalip.fabric.FabricConfigLoader;
import dev.sugawa.serverunneedglobalip.fabric.SugMod;
import dev.sugawa.serverunneedglobalip.fabric.config.ConfigFileException;
import dev.sugawa.serverunneedglobalip.minecraft.client.SugClientHolder;
import net.fabricmc.api.ClientModInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Mod entry point loaded only on the client. */
public final class SugClientMod implements ClientModInitializer {
    /** Logger named after the mod ID. */
    private static final Logger LOGGER = LoggerFactory.getLogger(SugMod.MOD_ID);

    /** Reads the config and makes it possible to connect to servers that have this mod. */
    @Override
    public void onInitializeClient() {
        SugClientHolder.initialize(new SugClient(loadConfig()));
    }

    /** Reads the config file. If it cannot be read, keeps the file and uses the default values. */
    private static ConfigProvider loadConfig() {
        try {
            return FabricConfigLoader.load(ConfigType.COMMON);
        } catch (ConfigFileException e) {
            LOGGER.error("Could not read the config file. Using the default values", e);
            return new DefaultConfigProvider();
        }
    }
}
