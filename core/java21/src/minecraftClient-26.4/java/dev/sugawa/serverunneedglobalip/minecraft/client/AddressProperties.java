package dev.sugawa.serverunneedglobalip.minecraft.client;

import dev.sugawa.serverunneedglobalip.core.client.TargetServer;
import java.net.InetSocketAddress;
import java.util.Optional;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.network.ServerConnectionDetails;

/**
 * Handles the values attached to an address besides the host name and port, such as an ID to pass
 * to the server. Available since 26.4.
 */
public final class AddressProperties {
    private AddressProperties() {}

    /**
     * Extracts only the host name and port from an address like {@code ID@hostname?key=value}.
     * Splits in the same order as Minecraft.
     */
    static String removeFrom(String address) {
        int queryStart = address.lastIndexOf('?');
        String withoutQuery = queryStart < 0 ? address : address.substring(0, queryStart);
        return withoutQuery.substring(withoutQuery.indexOf('@') + 1);
    }

    /** Extracts the host name and ID. This mod does not use the other values. */
    public static TargetServer targetOf(ServerAddress address) {
        String connectionId = address.getProperties().get(ServerConnectionDetails.KEY_ID);
        return new TargetServer(address.getHost(), Optional.ofNullable(connectionId));
    }

    /** Changes only the destination and keeps the attached values. */
    public static ServerAddress redirect(ServerAddress address, InetSocketAddress destination) {
        return address.withHostAndPort(
                destination.getAddress().getHostAddress(), destination.getPort());
    }
}
