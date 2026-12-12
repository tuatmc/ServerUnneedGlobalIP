package dev.sugawa.serverunneedglobalip.core.relay;

import java.net.InetSocketAddress;

/** Minecraftとの通信に使うアドレス. */
final class Loopback {
    /** JVMの設定によってIPv6にならないように明示する. */
    private static final String IPV4_LOOPBACK = "127.0.0.1";

    private Loopback() {}

    /** 指定したポートのアドレス. 0ならbindのときにOSが割り当てる. */
    static InetSocketAddress port(int port) {
        return new InetSocketAddress(IPV4_LOOPBACK, port);
    }
}
