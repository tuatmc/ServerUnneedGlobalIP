package dev.sugawa.serverunneedglobalip.forge.server;

import dev.sugawa.serverunneedglobalip.minecraft.server.SugServerLifecycle;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.event.server.FMLServerStartedEvent;
import net.minecraftforge.fml.event.server.FMLServerStoppedEvent;
import net.minecraftforge.fml.event.server.FMLServerStoppingEvent;
import net.minecraftforge.fml.loading.FMLPaths;

/** Dedicated server part of the mod. Passes the start and stop of Minecraft to the lifecycle. */
public final class SugServerMod {
    /** Runs the mod. */
    private final SugServerLifecycle lifecycle =
            new SugServerLifecycle(FMLPaths.CONFIGDIR.get(), FMLPaths.GAMEDIR.get());

    private SugServerMod() {}

    /** Makes the mod run along with the start and stop of Minecraft. */
    public static void register() {
        MinecraftForge.EVENT_BUS.register(new SugServerMod());
    }

    /** Starts after Minecraft listens. */
    @SubscribeEvent
    public void onStarted(FMLServerStartedEvent event) {
        MinecraftRunningServer minecraft = new MinecraftRunningServer(event.getServer());
        minecraft.showActualAddresses();
        lifecycle.start(minecraft);
    }

    /** Refuses new players. */
    @SubscribeEvent
    public void onStopping(FMLServerStoppingEvent event) {
        lifecycle.stopAccepting();
    }

    /** Stops after the players are disconnected. */
    @SubscribeEvent
    public void onStopped(FMLServerStoppedEvent event) {
        lifecycle.stop();
    }
}
