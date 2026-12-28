package dev.sugawa.serverunneedglobalip.forge.server;

import dev.sugawa.serverunneedglobalip.minecraft.server.SugServerLifecycle;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.EventPriority;

/**
 * Events for the start and stop of the server. Forge up to 1.21.5 registers them on the common
 * EVENT_BUS.
 */
final class ServerLifecycleEvents {
    private ServerLifecycleEvents() {}

    /**
     * Passes the start and stop to the lifecycle. The stop event comes after the players are
     * disconnected.
     */
    static void listen(SugServerLifecycle lifecycle) {
        MinecraftForge.EVENT_BUS.addListener(
                EventPriority.NORMAL,
                false,
                ServerStartedEvent.class,
                event -> lifecycle.start(event.getServer()));
        MinecraftForge.EVENT_BUS.addListener(
                EventPriority.NORMAL,
                false,
                ServerStoppingEvent.class,
                event -> lifecycle.stopAccepting());
        MinecraftForge.EVENT_BUS.addListener(
                EventPriority.NORMAL, false, ServerStoppedEvent.class, event -> lifecycle.stop());
    }
}
