package dev.sugawa.serverunneedglobalip.core.signaling.http;

import java.time.Duration;
import java.util.function.LongSupplier;

/**
 * Limit on the number of connect requests, without distinguishing their sources. The source IP
 * cannot be used because requests come through a tunnel.
 */
final class RequestRateLimit {
    /** Number of requests accepted in a row. Same as the limit on connections being established. */
    static final int STANDARD_BURST = 16;

    /** Time to restore capacity for one request. */
    static final Duration STANDARD_INTERVAL = Duration.ofSeconds(5);

    /** Maximum number of requests that can be accumulated. */
    private final int burst;

    /** Time to restore capacity for one request. */
    private final long intervalNanos;

    /** Current time. */
    private final LongSupplier nanoClock;

    /** Number of requests that can be accepted now. */
    private int available;

    /** Time from which the next restoration is counted. */
    private long refilledAt;

    RequestRateLimit(int burst, Duration interval, LongSupplier nanoClock) {
        this.burst = burst;
        this.intervalNanos = interval.toNanos();
        this.nanoClock = nanoClock;
        this.available = burst;
        this.refilledAt = nanoClock.getAsLong();
    }

    /** Creates a limit with the standard values. */
    static RequestRateLimit standard() {
        return new RequestRateLimit(STANDARD_BURST, STANDARD_INTERVAL, System::nanoTime);
    }

    /** Counts one request and returns true if it can be accepted. */
    synchronized boolean tryAcquire() {
        refill();
        if (available == 0) {
            return false;
        }
        available--;
        return true;
    }

    /** Returns the seconds until the next request can be accepted, rounded up. */
    synchronized long secondsUntilNext() {
        refill();
        long waitNanos = available > 0 ? 0 : refilledAt + intervalNanos - nanoClock.getAsLong();
        return -Math.floorDiv(-waitNanos, Duration.ofSeconds(1).toNanos());
    }

    /** Restores capacity for the elapsed time. */
    private void refill() {
        long now = nanoClock.getAsLong();
        long recovered = (now - refilledAt) / intervalNanos;
        if (recovered == 0) {
            return;
        }
        available = (int) Math.min(burst, available + recovered);
        refilledAt = available == burst ? now : refilledAt + recovered * intervalNanos;
    }
}
