package dev.sugawa.serverunneedglobalip.forge.server;

import dev.sugawa.serverunneedglobalip.minecraft.server.SugServerLifecycle;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;

/** Events for the start and stop of the server. Registered on the BUS of each event. */
final class ServerLifecycleEvents {
    private ServerLifecycleEvents() {}

    /**
     * Passes the start and stop to the lifecycle. The stop event comes after the players are
     * disconnected.
     */
    static void listen(SugServerLifecycle lifecycle) {
        ServerStartedEvent.BUS.addListener(event -> lifecycle.start(event.getServer()));
        ServerStoppingEvent.BUS.addListener(event -> lifecycle.stopAccepting());
        ServerStoppedEvent.BUS.addListener(event -> lifecycle.stop());
    }
}
