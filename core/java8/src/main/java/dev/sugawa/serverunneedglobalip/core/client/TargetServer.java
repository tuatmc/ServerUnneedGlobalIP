package dev.sugawa.serverunneedglobalip.core.client;

import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

/**
 * Server that the player entered. The same host with a different ID is a different target, because
 * the server's answer depends on the ID.
 */
public final class TargetServer {
    /** Host name in lower case. */
    private final String host;

    /** Connection ID to pass to the server, or empty if there is none. */
    private final Optional<String> connectionId;

    /** Converts the host name to lower case. */
    public TargetServer(String host, Optional<String> connectionId) {
        this.host = host.toLowerCase(Locale.ROOT);
        this.connectionId = connectionId;
    }

    /** Returns the host name in lower case. */
    public String host() {
        return host;
    }

    /** Returns the connection ID to pass to the server, or empty if there is none. */
    public Optional<String> connectionId() {
        return connectionId;
    }

    /** Compares the host name and the ID. */
    @Override
    public boolean equals(Object other) {
        if (!(other instanceof TargetServer)) {
            return false;
        }
        TargetServer server = (TargetServer) other;
        return host.equals(server.host) && connectionId.equals(server.connectionId);
    }

    /** Returns the hash code of the host name and the ID. */
    @Override
    public int hashCode() {
        return Objects.hash(host, connectionId);
    }

    /** Leaves out the ID so that it does not appear in logs. */
    @Override
    public String toString() {
        return host;
    }
}
