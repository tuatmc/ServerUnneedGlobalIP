package dev.sugawa.serverunneedglobalip.neoforge.client;

import dev.sugawa.serverunneedglobalip.core.SugException;
import dev.sugawa.serverunneedglobalip.core.client.SugClient;
import dev.sugawa.serverunneedglobalip.core.config.ConfigProvider;
import dev.sugawa.serverunneedglobalip.core.config.ConfigType;
import dev.sugawa.serverunneedglobalip.minecraft.client.SugClientHolder;
import dev.sugawa.serverunneedglobalip.neoforge.NeoForgeConfigProvider;
import dev.sugawa.serverunneedglobalip.neoforge.SugMod;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Mod entry point loaded only on the client. */
@Mod(value = SugMod.MOD_ID, dist = Dist.CLIENT)
public final class SugClientMod {
    /** Logger named after the mod ID. */
    private static final Logger LOGGER = LoggerFactory.getLogger(SugMod.MOD_ID);

    /** Reads the config and makes it possible to connect to servers that have this mod. */
    public SugClientMod(ModContainer container) {
        SugClientHolder.initialize(new SugClient(loadConfig(container)));
    }

    /** Reads the config file. If it cannot be read, keeps the file and uses the default values. */
    private static ConfigProvider loadConfig(ModContainer container) {
        try {
            return NeoForgeConfigProvider.load(container, ConfigType.COMMON);
        } catch (SugException e) {
            LOGGER.error("Could not read the config file. Using the default values", e);
            return NeoForgeConfigProvider.defaults();
        }
    }
}
