package dev.sugawa.serverunneedglobalip.forge.client;

import dev.sugawa.serverunneedglobalip.core.client.SugClient;
import dev.sugawa.serverunneedglobalip.core.client.TargetServer;
import dev.sugawa.serverunneedglobalip.minecraft.client.HttpModePing;
import java.net.UnknownHostException;
import java.util.Optional;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.network.OldServerPinger;

/** Status ping of the server list that also finds servers exposed over https. */
final class SugServerPinger extends OldServerPinger {
    /** Does the normal status pings. It may be the one of another mod. */
    private final OldServerPinger normal;

    SugServerPinger(OldServerPinger normal) {
        this.normal = normal;
    }

    /**
     * Pings normally first. Asks over https only if that cannot connect in time and the address may
     * be a server exposed over https. Called on a thread for status pings.
     */
    @Override
    public void ping(ServerData server) throws UnknownHostException {
        if (!SugClient.mayBeHttpServer(server.serverIP)) {
            normal.ping(server);
            return;
        }
        HttpModePing.ping(
                new TargetServer(server.serverIP, Optional.empty()),
                () -> normal.ping(server),
                listed -> HttpServerEntry.show(server, listed));
    }

    @Override
    public void pingPendingNetworks() {
        normal.pingPendingNetworks();
    }

    @Override
    public void clearPendingNetworks() {
        normal.clearPendingNetworks();
    }
}
