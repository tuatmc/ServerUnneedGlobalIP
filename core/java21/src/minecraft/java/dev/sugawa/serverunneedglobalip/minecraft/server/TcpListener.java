package dev.sugawa.serverunneedglobalip.minecraft.server;

import java.net.InetSocketAddress;

/** TCP listener of Minecraft. A mixin implements this on ServerConnectionListener. */
public interface TcpListener {
    /**
     * Returns the address that is actually listened on. Even if server-port is 0, it has the port
     * assigned by the OS.
     */
    InetSocketAddress sugTcpAddress();
}
