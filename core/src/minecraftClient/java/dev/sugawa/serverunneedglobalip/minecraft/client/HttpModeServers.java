package dev.sugawa.serverunneedglobalip.minecraft.client;

import dev.sugawa.serverunneedglobalip.core.client.TargetServer;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.SharedConstants;
import net.minecraft.client.multiplayer.resolver.ServerAddress;

/**
 * Hosts that the server list found to be exposed over https. When joining, this mod connects to
 * them without trying the normal connection.
 */
public final class HttpModeServers {
    /**
     * Servers that answered the last status ping over HTTP. The ID is remembered too, so that
     * results do not mix with entries of the same host that have a different ID.
     */
    private static final Set<TargetServer> SERVERS = ConcurrentHashMap.newKeySet();

    private HttpModeServers() {}

    /**
     * Returns whether the server list entry is a server exposed over https. As in the status ping,
     * an address with a port is treated as a normal server, even if it is the default port.
     *
     * @param entryAddress address entered in the entry
     */
    public static boolean contains(String entryAddress) {
        return containsHost(AddressProperties.removeFrom(entryAddress));
    }

    /**
     * Returns whether the server to join is exposed over https. A transfer destination always has a
     * port, so the default port is treated as no port.
     *
     * @param entryAddress address of the entry used to join. In a transfer, it is that of the
     *     transferring server and differs from the server to join
     */
    public static boolean contains(ServerAddress destination, String entryAddress) {
        if (destination.equals(ServerAddress.parseString(entryAddress))) {
            return contains(entryAddress);
        }
        return destination.getPort() == SharedConstants.DEFAULT_MINECRAFT_PORT
                && containsHost(destination.getHost());
    }

    /** Remembers the server as exposed over https. */
    static void remember(TargetServer server) {
        SERVERS.add(server);
    }

    /** Forgets the server because it did not answer the status ping. */
    static void forget(TargetServer server) {
        SERVERS.remove(server);
    }

    /** Forgets the host under every ID because it was a normal server. */
    static void forgetHost(String host) {
        SERVERS.removeIf(server -> server.host().equalsIgnoreCase(host));
    }

    /**
     * Returns whether the host name is remembered. A match with any ID is enough. Remembered host
     * names have no port.
     */
    private static boolean containsHost(String host) {
        return SERVERS.stream().anyMatch(server -> server.host().equalsIgnoreCase(host));
    }
}
