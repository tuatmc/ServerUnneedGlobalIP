package dev.sugawa.serverunneedglobalip.core.stream;

import java.time.Duration;
import java.util.OptionalLong;

/** Detector of an acknum that does not advance while the unacknowledged data is at its limit. */
final class StallDetector {
    /** Time until aborting. Same as the Minecraft timeout. */
    private static final long LIMIT_NANOS = Duration.ofSeconds(30).toNanos();

    /** Deadline for aborting. */
    private final Deadline deadline = new Deadline();

    /** Applies a change in the unacknowledged data. */
    void update(int unackedBytes, boolean progressed, long nowNanos) {
        if (unackedBytes < ReliableStream.MAX_BUFFERED_BYTES) {
            deadline.disarm();
        } else if (progressed || !deadline.isArmed()) {
            deadline.arm(nowNanos + LIMIT_NANOS);
        }
    }

    /** Stops the detection. */
    void stop() {
        deadline.disarm();
    }

    /** Returns whether the time to abort has passed. */
    boolean isStalled(long nowNanos) {
        return deadline.isReached(nowNanos);
    }

    /** Returns the time to abort. */
    OptionalLong at() {
        return deadline.at();
    }
}
