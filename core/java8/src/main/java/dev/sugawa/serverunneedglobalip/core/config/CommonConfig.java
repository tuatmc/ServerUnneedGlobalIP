package dev.sugawa.serverunneedglobalip.core.config;

import java.time.Duration;

/** Settings shared by the server and the client. */
public final class CommonConfig {
    /** Address of STUN server 1. */
    private final String stun1;

    /** Address of STUN server 2. */
    private final String stun2;

    /** Timeout of the STUN check. */
    private final Duration checkTimeout;

    /** Timeout of the HELLO packets. */
    private final Duration helloTimeout;

    /** Number of HELLO packets to send. */
    private final int helloCount;

    /** Retransmission timeout. */
    private final Duration retransmitTimeout;

    /** Time to wait before sending an ACK packet. */
    private final Duration ackDelay;

    public CommonConfig(
            String stun1,
            String stun2,
            Duration checkTimeout,
            Duration helloTimeout,
            int helloCount,
            Duration retransmitTimeout,
            Duration ackDelay) {
        this.stun1 = stun1;
        this.stun2 = stun2;
        this.checkTimeout = checkTimeout;
        this.helloTimeout = helloTimeout;
        this.helloCount = helloCount;
        this.retransmitTimeout = retransmitTimeout;
        this.ackDelay = ackDelay;
    }

    /** Returns the address of STUN server 1. */
    public String stun1() {
        return stun1;
    }

    /** Returns the address of STUN server 2. */
    public String stun2() {
        return stun2;
    }

    /** Returns the timeout of the STUN check. */
    public Duration checkTimeout() {
        return checkTimeout;
    }

    /** Returns the timeout of the HELLO packets. */
    public Duration helloTimeout() {
        return helloTimeout;
    }

    /** Returns the number of HELLO packets to send. */
    public int helloCount() {
        return helloCount;
    }

    /** Returns the retransmission timeout. */
    public Duration retransmitTimeout() {
        return retransmitTimeout;
    }

    /** Returns the time to wait before sending an ACK packet. */
    public Duration ackDelay() {
        return ackDelay;
    }
}
