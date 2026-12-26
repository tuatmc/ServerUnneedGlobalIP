package dev.sugawa.serverunneedglobalip.core.server;

import dev.sugawa.serverunneedglobalip.core.srvus.SrvUsException;
import dev.sugawa.serverunneedglobalip.core.srvus.SrvUsListener;
import dev.sugawa.serverunneedglobalip.core.srvus.SrvUsTunnel;
import dev.sugawa.serverunneedglobalip.core.srvus.SshKey;
import java.io.Closeable;
import java.nio.file.Path;

/** How to start the srv.us tunnel. */
@FunctionalInterface
interface TunnelOpener {
    /**
     * Starts the tunnel without waiting until it is connected. The arguments are the same as for
     * {@link SrvUsTunnel#create}.
     */
    Closeable open(
            Path gameDirectory, SshKey key, String user, int httpPort, SrvUsListener listener)
            throws SrvUsException;

    /** Connects to the real srv.us. */
    static Closeable openSrvUs(
            Path gameDirectory, SshKey key, String user, int httpPort, SrvUsListener listener)
            throws SrvUsException {
        SrvUsTunnel tunnel = SrvUsTunnel.create(gameDirectory, key, user, httpPort, listener);
        tunnel.start();
        return tunnel;
    }
}
