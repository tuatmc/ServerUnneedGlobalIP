package dev.sugawa.serverunneedglobalip.core.client;

import dev.sugawa.serverunneedglobalip.core.signaling.ServerInfo;
import java.time.Duration;
import java.util.Optional;

/** What the server list shows. */
public final class ListedServer {
    /** Server info. */
    private final ServerInfo info;

    /** Time from the request for the server info to its answer. */
    private final Duration answerTime;

    /** Reason why the NAT check failed, or empty if it succeeded. */
    private final Optional<Exception> natFailure;

    public ListedServer(ServerInfo info, Duration answerTime, Optional<Exception> natFailure) {
        this.info = info;
        this.answerTime = answerTime;
        this.natFailure = natFailure;
    }

    /** Returns the server info. */
    public ServerInfo info() {
        return info;
    }

    /** Returns the time from the request for the server info to its answer. */
    public Duration answerTime() {
        return answerTime;
    }

    /** Returns the reason why the NAT check failed, or empty if it succeeded. */
    public Optional<Exception> natFailure() {
        return natFailure;
    }
}
