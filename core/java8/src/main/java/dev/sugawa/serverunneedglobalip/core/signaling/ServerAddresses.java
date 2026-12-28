package dev.sugawa.serverunneedglobalip.core.signaling;

import java.net.InetSocketAddress;

/** Server addresses used to connect. */
public final class ServerAddresses {
    /** Global address. */
    private final InetSocketAddress global;

    /** LAN address. */
    private final InetSocketAddress lan;

    public ServerAddresses(InetSocketAddress global, InetSocketAddress lan) {
        this.global = global;
        this.lan = lan;
    }

    /** Returns the global address. */
    public InetSocketAddress global() {
        return global;
    }

    /** Returns the LAN address. */
    public InetSocketAddress lan() {
        return lan;
    }
}
