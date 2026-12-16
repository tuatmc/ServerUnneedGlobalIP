package dev.sugawa.serverunneedglobalip.core.udp;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.NetworkInterface;
import java.net.StandardProtocolFamily;
import java.net.UnknownHostException;
import java.nio.channels.DatagramChannel;

/**
 * 相手に届く経路の手元側.
 *
 * @param address ローカルアドレス
 * @param mtu インターフェースのMTU
 */
public record LocalRoute(InetAddress address, int mtu) {
    /** パケットを出さずに経路を調べる. */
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
