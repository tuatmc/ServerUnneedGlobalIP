package dev.sugawa.serverunneedglobalip.core.stream;

import java.util.OptionalLong;

/** Timer that decides when to send ACK packets. */
final class AckTimer {
    /** Delay before sending an ACK. */
    private final long delayNanos;

    /** Deadline for sending an ACK. */
    private final Deadline deadline = new Deadline();

    /** Whether to send an ACK immediately. */
    private boolean due;

    /** Creates a timer with the delay. */
    AckTimer(long delayNanos) {
        this.delayNanos = delayNanos;
    }

    /** Sends an ACK after the delay. Does not extend the delay if already waiting. */
    void schedule(long nowNanos) {
        if (!due && !deadline.isArmed()) {
            deadline.arm(nowNanos + delayNanos);
        }
    }

    /** Sends an ACK without waiting. */
    void sendNow() {
        deadline.disarm();
        due = true;
    }

    /** Sends an ACK if the deadline has passed. */
    void advance(long nowNanos) {
        if (deadline.isReached(nowNanos)) {
            sendNow();
        }
    }

    /** Cancels the ACK because an acknum was sent. */
    void acknumSent() {
        deadline.disarm();
        due = false;
    }

    /** Returns whether to send an ACK immediately. */
    boolean isDue() {
        return due;
    }

    /** Returns the deadline for sending an ACK. */
    OptionalLong at() {
        return deadline.at();
    }
}
