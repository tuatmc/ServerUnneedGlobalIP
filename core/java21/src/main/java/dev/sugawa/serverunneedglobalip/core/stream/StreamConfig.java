package dev.sugawa.serverunneedglobalip.core.stream;

import java.time.Duration;

/**
 * Stream settings.
 *
 * @param retransmitTimeout retransmission timeout
 * @param ackDelay delay from receiving DATA to sending an ACK
 * @param maxPayloadSize maximum number of payload bytes in DATA. The Path MTU is not probed if this
 *     is 1200 or less
 */
public record StreamConfig(Duration retransmitTimeout, Duration ackDelay, int maxPayloadSize) {

    /** Rejects values with which retransmission or splitting of data would never end. */
    public StreamConfig {
        if (!retransmitTimeout.isPositive() || ackDelay.isNegative() || maxPayloadSize < 1) {
            throw new IllegalArgumentException("retransmitTimeout, ackDelay or maxPayloadSize");
        }
    }
}
