package dev.sugawa.serverunneedglobalip.neoforge.server;

import dev.sugawa.serverunneedglobalip.minecraft.server.MinecraftRunningServer;
import dev.sugawa.serverunneedglobalip.minecraft.server.SugServerLifecycle;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;

/** Dedicated server part of the mod. Passes the start and stop of Minecraft to the lifecycle. */
public final class SugServerMod {
    /** Runs the mod. */
    private final SugServerLifecycle lifecycle =
            new SugServerLifecycle(FMLPaths.CONFIGDIR.get(), FMLPaths.GAMEDIR.get());

    private SugServerMod() {}

    /** Makes the mod run along with the start and stop of Minecraft. */
    public static void register() {
        NeoForge.EVENT_BUS.register(new SugServerMod());
    }

    /** Starts after Minecraft listens. */
    @SubscribeEvent
    public void onStarted(ServerStartedEvent event) {
        lifecycle.start(new MinecraftRunningServer(event.getServer()));
    }

    /** Refuses new players. */
    @SubscribeEvent
    public void onStopping(ServerStoppingEvent event) {
        lifecycle.stopAccepting();
    }

    /** Stops after the players are disconnected. */
    @SubscribeEvent
    public void onStopped(ServerStoppedEvent event) {
        lifecycle.stop();
    }
}
