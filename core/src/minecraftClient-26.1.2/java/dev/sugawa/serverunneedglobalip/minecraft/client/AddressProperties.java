package dev.sugawa.serverunneedglobalip.minecraft.client;

import dev.sugawa.serverunneedglobalip.core.client.TargetServer;
import java.net.InetSocketAddress;
import java.util.Optional;
import net.minecraft.client.multiplayer.resolver.ServerAddress;

/**
 * Handles the values attached to an address besides the host name and port. They do not exist in
 * Minecraft before 26.4.
 */
public final class AddressProperties {
    private AddressProperties() {}

    /**
     * Removes the values from the entered address. There are never any, so it is returned as is.
     */
    static String removeFrom(String address) {
        return address;
    }

    /** Extracts the host name. There is no ID. */
    public static TargetServer targetOf(ServerAddress address) {
        return new TargetServer(address.getHost(), Optional.empty());
    }

    /** Changes the destination. */
    public static ServerAddress redirect(ServerAddress address, InetSocketAddress destination) {
        return new ServerAddress(destination.getAddress().getHostAddress(), destination.getPort());
    }
}
