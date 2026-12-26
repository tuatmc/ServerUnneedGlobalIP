package dev.sugawa.serverunneedglobalip.core.client;

import dev.sugawa.serverunneedglobalip.core.signaling.ServerInfo;
import java.util.Optional;

/** What the server list shows. */
public final class ListedServer {
    /** Server info. */
    private final ServerInfo info;

    /** Reason why the NAT check failed, or empty if it succeeded. */
    private final Optional<Exception> natFailure;

    public ListedServer(ServerInfo info, Optional<Exception> natFailure) {
        this.info = info;
        this.natFailure = natFailure;
    }

    /** Returns the server info. */
    public ServerInfo info() {
        return info;
    }

    /** Returns the reason why the NAT check failed, or empty if it succeeded. */
    public Optional<Exception> natFailure() {
        return natFailure;
    }
}
