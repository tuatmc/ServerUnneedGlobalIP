package dev.sugawa.serverunneedglobalip.core.udp;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.NetworkInterface;
import java.net.StandardProtocolFamily;
import java.net.UnknownHostException;
import java.nio.channels.DatagramChannel;

/**
 * Local side of the route to the peer.
 *
 * @param address local address
 * @param mtu MTU of the interface
 */
public record LocalRoute(InetAddress address, int mtu) {
    /** Looks up the route without sending any packet. */
    public static LocalRoute to(InetSocketAddress remote) throws IOException {
        if (remote.isUnresolved()) {
            throw new UnknownHostException(remote.getHostString());
        }
        try (DatagramChannel probe = DatagramChannel.open(StandardProtocolFamily.INET)) {
            probe.connect(remote);
            InetAddress local = ((InetSocketAddress) probe.getLocalAddress()).getAddress();
            NetworkInterface networkInterface = NetworkInterface.getByInetAddress(local);
            if (networkInterface == null) {
                throw new IOException("No network interface with a route was found");
            }
            return new LocalRoute(local, networkInterface.getMTU());
        }
    }
}
