package dev.sugawa.serverunneedglobalip.core.udp;

import java.net.InetSocketAddress;
import java.nio.ByteBuffer;

/** Handler of received datagrams. */
@FunctionalInterface
public interface DatagramHandler {
    /**
     * Called on the receive thread. Returns true if the data was handled, and it is then not passed
     * to later handlers. Must not modify the contents.
     */
    boolean handle(InetSocketAddress from, ByteBuffer data);
}
