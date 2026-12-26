package dev.sugawa.serverunneedglobalip.core.stream;

import java.time.Duration;

/** Stream settings. */
public final class StreamConfig {
    /** Retransmission timeout. */
    private final Duration retransmitTimeout;

    /** Delay from receiving DATA to sending an ACK. */
    private final Duration ackDelay;

    /** Rejects values with which retransmission would never end. */
    public StreamConfig(Duration retransmitTimeout, Duration ackDelay) {
        if (retransmitTimeout.isNegative() || retransmitTimeout.isZero() || ackDelay.isNegative()) {
            throw new IllegalArgumentException("retransmitTimeout or ackDelay");
        }
        this.retransmitTimeout = retransmitTimeout;
        this.ackDelay = ackDelay;
    }

    /** Returns the retransmission timeout. */
    public Duration retransmitTimeout() {
        return retransmitTimeout;
    }

    /** Returns the delay from receiving DATA to sending an ACK. */
    public Duration ackDelay() {
        return ackDelay;
    }
}
