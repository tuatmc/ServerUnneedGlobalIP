package dev.sugawa.serverunneedglobalip.core.client;

import java.util.Locale;
import java.util.Optional;

/**
 * Server that the player entered. The same host with a different ID is a different target, because
 * the server's answer depends on the ID.
 *
 * @param host host name. Converted to lower case
 * @param connectionId connection ID to pass to the server, or empty if there is none
 */
public record TargetServer(String host, Optional<String> connectionId) {
    public TargetServer {
        host = host.toLowerCase(Locale.ROOT);
    }

    /** Leaves out the ID so that it does not appear in logs. */
    @Override
    public String toString() {
        return host;
    }
}
