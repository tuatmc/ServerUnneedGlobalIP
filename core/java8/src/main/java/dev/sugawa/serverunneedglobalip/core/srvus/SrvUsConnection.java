package dev.sugawa.serverunneedglobalip.core.srvus;

import java.io.Closeable;

/** One connection to srv.us. Everything except {@link #close} is called from a single thread. */
interface SrvUsConnection extends Closeable {
    /** Connects and exposes the HTTP listener. Blocks until the addresses are decided. */
    SrvUsAddresses open() throws SrvUsException;

    /** Blocks after {@link #open} until disconnected or closed. */
    void awaitDisconnected();

    /**
     * Disconnects. May be called from any thread and does not block. A running {@link #open} fails.
     */
    @Override
    void close();
}
