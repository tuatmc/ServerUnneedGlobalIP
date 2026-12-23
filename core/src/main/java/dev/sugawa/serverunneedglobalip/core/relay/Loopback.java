package dev.sugawa.serverunneedglobalip.core.relay;

import java.net.InetSocketAddress;

/** Address used to communicate with Minecraft. */
final class Loopback {
    /** Set explicitly so that JVM settings do not turn it into IPv6. */
    private static final String IPV4_LOOPBACK = "127.0.0.1";

    private Loopback() {}

    /** Returns the address with the given port. If the port is 0, the OS assigns one on bind. */
    static InetSocketAddress port(int port) {
        return new InetSocketAddress(IPV4_LOOPBACK, port);
    }
}
