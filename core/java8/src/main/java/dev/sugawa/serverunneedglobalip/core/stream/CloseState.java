package dev.sugawa.serverunneedglobalip.core.stream;

import java.util.OptionalLong;

/** Progress of closing. */
final class CloseState {
    /** Multiple of the retransmission timeout used as the limit. */
    private static final int LIMIT_FACTOR = 5;

    /** Time limit from this side's FIN or the peer's FIN until the stream is discarded. */
    private final long limitNanos;

    /** Deadline for discarding the stream. */
    private final Deadline limit = new Deadline();

    /** Whether this side has finished sending. */
    private boolean finishing;

    /** Whether a FIN is waiting to be sent. */
    private boolean finPending;

    /** Whether the stream may be discarded. */
    private boolean finished;

    /** Whether the stream was aborted because the ACKs did not advance. */
    private boolean stalled;

    /** Number of bytes that did not arrive before the limit. */
    private int missingBytes;

    /** Creates the state with the retransmission timeout. */
    CloseState(long retransmitNanos) {
        limitNanos = retransmitNanos * LIMIT_FACTOR;
    }

    /** Ends sending on this side and queues a FIN. */
    void startFinishing(long nowNanos) {
        finishing = true;
        finPending = true;
        startLimit(nowNanos);
    }

    /** Sets the starting point of the limit. */
    void startLimit(long nowNanos) {
        limit.arm(nowNanos + limitNanos);
    }

    /** Returns whether the limit has passed. */
    boolean isLimitReached(long nowNanos) {
        return limit.isReached(nowNanos);
    }

    /** Returns the time of the limit. */
    OptionalLong limitAt() {
        return limit.at();
    }

    /** Marks the stream as ready to be discarded. */
    void complete() {
        finished = true;
    }

    /** Aborts because the limit has passed. */
    void expire(int missingBytes) {
        this.missingBytes = missingBytes;
        finished = true;
    }

    /** Queues a FIN and aborts because the ACKs do not advance. */
    void stall() {
        stalled = true;
        finPending = true;
        finished = true;
    }

    /** Takes out the FIN if one is waiting to be sent. */
    boolean pollFin() {
        boolean pending = finPending;
        finPending = false;
        return pending;
    }

    /** Returns whether this side has finished sending. */
    boolean isFinishing() {
        return finishing;
    }

    /** Returns whether the stream may be discarded. */
    boolean isFinished() {
        return finished;
    }

    /** Returns whether the stream was aborted because the ACKs did not advance. */
    boolean isStalled() {
        return stalled;
    }

    /** Returns the number of bytes that did not arrive before the limit. */
    int missingBytes() {
        return missingBytes;
    }
}
