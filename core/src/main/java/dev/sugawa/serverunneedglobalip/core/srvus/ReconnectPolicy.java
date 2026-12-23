package dev.sugawa.serverunneedglobalip.core.srvus;

import java.time.Duration;

/**
 * Delay before reconnecting.
 *
 * @param minDelay first delay
 * @param maxDelay maximum delay while failures continue. A connection that lasts at least this long
 *     resets the delay to the first one
 */
record ReconnectPolicy(Duration minDelay, Duration maxDelay) {
    /** Standard values. */
    static final ReconnectPolicy DEFAULT =
            new ReconnectPolicy(Duration.ofSeconds(1), Duration.ofSeconds(30));

    /**
     * Returns the next delay. {@code previous} is the previous delay, 0 at first. {@code connected}
     * is how long the connection lasted.
     */
    Duration nextDelay(Duration previous, Duration connected) {
        if (previous.isZero() || connected.compareTo(maxDelay) >= 0) {
            return minDelay;
        }
        Duration doubled = previous.multipliedBy(2);
        return doubled.compareTo(maxDelay) < 0 ? doubled : maxDelay;
    }
}
