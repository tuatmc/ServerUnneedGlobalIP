package dev.sugawa.serverunneedglobalip.core.server;

import dev.sugawa.serverunneedglobalip.core.srvus.SrvUsException;
import dev.sugawa.serverunneedglobalip.core.srvus.SrvUsListener;
import dev.sugawa.serverunneedglobalip.core.srvus.SrvUsTunnel;
import dev.sugawa.serverunneedglobalip.core.srvus.SshKey;
import java.io.Closeable;
import java.nio.file.Path;

/** srv.usのトンネルの始め方. */
@FunctionalInterface
interface TunnelOpener {
    /** つながるのを待たずに始める. 引数は{@link SrvUsTunnel#create}と同じ. */
    Closeable open(
            Path gameDirectory, SshKey key, String user, int httpPort, SrvUsListener listener)
            throws SrvUsException;

    /** 実際のsrv.usにつなぐ. */
    static Closeable openSrvUs(
            Path gameDirectory, SshKey key, String user, int httpPort, SrvUsListener listener)
            throws SrvUsException {
        SrvUsTunnel tunnel = SrvUsTunnel.create(gameDirectory, key, user, httpPort, listener);
        tunnel.start();
        return tunnel;
    }
}
