package dev.sugawa.serverunneedglobalip.minecraft.client;

import java.net.UnknownHostException;

/**
 * Vanilla status ping of the server list. Blocks until the TCP connection is made, and throws an
 * exception if it cannot be made.
 */
@FunctionalInterface
public interface NormalPing {
    /** Starts the status ping. */
    void ping() throws UnknownHostException;
}
