package dev.sugawa.serverunneedglobalip.core.session;

import java.time.Duration;

/** Settings of a session. */
public final class SessionConfig {
    /** Total time limit for establishing the connection. */
    private final Duration helloTimeout;

    /** Number of HELLOs to send within the time limit. */
    private final int helloCount;

    /** Retransmission timeout. */
    private final Duration retransmitTimeout;

    /** Time to wait after receiving DATA before sending an ACK. */
    private final Duration ackDelay;

    public SessionConfig(
            Duration helloTimeout, int helloCount, Duration retransmitTimeout, Duration ackDelay) {
        this.helloTimeout = helloTimeout;
        this.helloCount = helloCount;
        this.retransmitTimeout = retransmitTimeout;
        this.ackDelay = ackDelay;
    }

    /** Returns the total time limit for establishing the connection. */
    public Duration helloTimeout() {
        return helloTimeout;
    }

    /** Returns the number of HELLOs to send within the time limit. */
    public int helloCount() {
        return helloCount;
    }

    /** Returns the retransmission timeout. */
    public Duration retransmitTimeout() {
        return retransmitTimeout;
    }

    /** Returns the time to wait after receiving DATA before sending an ACK. */
    public Duration ackDelay() {
        return ackDelay;
    }
}
