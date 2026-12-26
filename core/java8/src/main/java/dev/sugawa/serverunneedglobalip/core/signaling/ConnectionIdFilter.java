package dev.sugawa.serverunneedglobalip.core.signaling;

import java.util.Optional;

/** Filter that chooses which peers to answer by connection ID. */
@FunctionalInterface
public interface ConnectionIdFilter {
    /**
     * Returns whether to answer the peer that sent this ID. Empty if none was sent. Called on a
     * handler thread for every request.
     */
    boolean accepts(Optional<String> connectionId);
}
