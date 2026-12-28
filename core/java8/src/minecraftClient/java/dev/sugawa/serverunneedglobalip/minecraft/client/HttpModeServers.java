package dev.sugawa.serverunneedglobalip.minecraft.client;

import dev.sugawa.serverunneedglobalip.core.client.TargetServer;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Hosts that the server list found to be exposed over https. When joining, this mod connects to
 * them without trying the normal connection.
 */
public final class HttpModeServers {
    /** Servers that answered the last status ping over HTTP. */
    private static final Set<TargetServer> SERVERS = ConcurrentHashMap.newKeySet();

    private HttpModeServers() {}

    /**
     * Returns whether the server list entry is a server exposed over https. As in the status ping,
     * an address with a port is treated as a normal server, even if it is the default port.
     *
     * @param entryAddress address entered in the entry
     */
    public static boolean contains(String entryAddress) {
        return SERVERS.stream().anyMatch(server -> server.host().equalsIgnoreCase(entryAddress));
    }

    /**
     * Returns whether joining leads to a server exposed over https. False for the relay of this
     * mod, which is joined with the same entry.
     *
     * @param destinationHost host name to connect to
     * @param entryAddress address entered in the entry used to join
     */
    public static boolean contains(String destinationHost, String entryAddress) {
        return contains(entryAddress) && contains(destinationHost);
    }

    /** Remembers the server as exposed over https. */
    static void remember(TargetServer server) {
        SERVERS.add(server);
    }

    /** Forgets the server because it did not answer the status ping, or was a normal server. */
    static void forget(TargetServer server) {
        SERVERS.remove(server);
    }
}
