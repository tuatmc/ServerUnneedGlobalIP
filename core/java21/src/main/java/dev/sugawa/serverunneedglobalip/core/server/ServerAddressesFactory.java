package dev.sugawa.serverunneedglobalip.core.server;

import dev.sugawa.serverunneedglobalip.core.SugException;
import dev.sugawa.serverunneedglobalip.core.signaling.ServerAddresses;
import dev.sugawa.serverunneedglobalip.core.stun.StunServerResolver;
import dev.sugawa.serverunneedglobalip.core.udp.LocalRoute;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;

/**
 * Creates the current addresses to return in the server info.
 *
 * @param serverIp configured LAN IP address. Detected automatically if empty
 * @param stunServer external destination used to find the LAN IP address
 * @param minecraftPort TCP port that Minecraft listens on
 */
record ServerAddressesFactory(String serverIp, String stunServer, int minecraftPort) {

    /** Creates the addresses with the current LAN address. */
    ServerAddresses create(InetSocketAddress global) throws SugException, IOException {
        InetSocketAddress lan = new InetSocketAddress(lanAddress(), minecraftPort);
        return new ServerAddresses(global, lan);
    }

    /**
     * Returns the configured address. If there is none, selects the address used on the route to
     * the outside.
     */
    private InetAddress lanAddress() throws SugException, IOException {
        return serverIp.isEmpty()
                ? LocalRoute.to(StunServerResolver.resolve(stunServer)).address()
                : InetAddress.getByName(serverIp);
    }
}
