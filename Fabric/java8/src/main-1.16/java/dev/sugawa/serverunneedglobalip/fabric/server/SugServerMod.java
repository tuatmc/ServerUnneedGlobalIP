package dev.sugawa.serverunneedglobalip.fabric.server;

import dev.sugawa.serverunneedglobalip.minecraft.server.MinecraftRunningServer;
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
        FabricLoader loader = FabricLoader.getInstance();
        SugServerLifecycle lifecycle =
                new SugServerLifecycle(loader.getConfigDir(), loader.getGameDir());
        ServerLifecycleEvents.SERVER_STARTED.register(
                minecraft -> lifecycle.start(new MinecraftRunningServer(minecraft)));
        ServerLifecycleEvents.SERVER_STOPPING.register(minecraft -> lifecycle.stopAccepting());
        ServerLifecycleEvents.SERVER_STOPPED.register(minecraft -> lifecycle.stop());
    }
}
