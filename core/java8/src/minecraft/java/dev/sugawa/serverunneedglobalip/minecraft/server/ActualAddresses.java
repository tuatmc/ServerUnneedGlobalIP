package dev.sugawa.serverunneedglobalip.minecraft.server;

import dev.sugawa.serverunneedglobalip.core.relay.PlayerAddresses;
import java.net.InetSocketAddress;
import java.net.SocketAddress;

/**
 * Replaces the source address seen by Minecraft with the actual IP of the player. Held statically
 * because a process has only one dedicated server.
 */
public final class ActualAddresses {
    /** Actual IPs of the relayed players. Empty before relaying starts and after it ends. */
    private static volatile PlayerAddresses players = new PlayerAddresses();

    private ActualAddresses() {}

    /** Sets the mapping to use. Call before relaying starts. */
    static void use(PlayerAddresses addresses) {
        players = addresses;
    }

    /**
     * Returns the address with only the IP replaced by the actual one if the connection is relayed.
     * The port is kept so that connections from the same IP can be told apart in the log. Any other
     * address is returned as is.
     */
    public static SocketAddress resolve(SocketAddress remote) {
        if (!(remote instanceof InetSocketAddress)) {
            return remote;
        }
        InetSocketAddress tcpRemote = (InetSocketAddress) remote;
        return players.find(tcpRemote)
                .map(actual -> new InetSocketAddress(actual, tcpRemote.getPort()))
                .orElse(tcpRemote);
    }
}
