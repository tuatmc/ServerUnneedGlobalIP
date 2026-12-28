package dev.sugawa.serverunneedglobalip.fabric.server;

import dev.sugawa.serverunneedglobalip.core.config.ConfigType;
import dev.sugawa.serverunneedglobalip.fabric.FabricConfigLoader;
import dev.sugawa.serverunneedglobalip.minecraft.server.SugServerLifecycle;
import net.fabricmc.api.DedicatedServerModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.loader.api.FabricLoader;

/** Mod entry point loaded only on the dedicated server. */
public final class SugServerMod implements DedicatedServerModInitializer {
    /**
     * Makes the mod run along with the start and stop of Minecraft. The stop event comes after the
     * players are disconnected.
     */
    @Override
    public void onInitializeServer() {
        SugServerLifecycle lifecycle =
                new SugServerLifecycle(
                        () -> FabricConfigLoader.load(ConfigType.COMMON, ConfigType.SERVER),
                        FabricLoader.getInstance().getGameDir());
        ServerLifecycleEvents.SERVER_STARTED.register(lifecycle::start);
        ServerLifecycleEvents.SERVER_STOPPING.register(minecraft -> lifecycle.stopAccepting());
        ServerLifecycleEvents.SERVER_STOPPED.register(minecraft -> lifecycle.stop());
    }
}
