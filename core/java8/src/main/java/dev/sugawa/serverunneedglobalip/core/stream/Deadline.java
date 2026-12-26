package dev.sugawa.serverunneedglobalip.core.stream;

import java.util.OptionalLong;
import java.util.stream.Stream;

/** Deadline that can be cleared. Times are compared by their difference. */
final class Deadline {
    /** Whether a deadline is set. */
    private boolean armed;

    /** Time of the deadline. */
    private long atNanos;

    /** Sets the deadline. */
    void arm(long atNanos) {
        this.atNanos = atNanos;
        armed = true;
    }

    /** Clears the deadline. */
    void disarm() {
        armed = false;
    }

    /** Returns whether a deadline is set. */
    boolean isArmed() {
        return armed;
    }

    /** Returns whether the deadline has passed. */
    boolean isReached(long nowNanos) {
        return armed && nowNanos - atNanos >= 0;
    }

    /** Returns the time of the deadline, or empty if none is set. */
    OptionalLong at() {
        return armed ? OptionalLong.of(atNanos) : OptionalLong.empty();
    }

    /** Returns the earliest time. */
    static OptionalLong earliest(OptionalLong... candidates) {
        return Stream.of(candidates)
                .filter(OptionalLong::isPresent)
                .mapToLong(OptionalLong::getAsLong)
                .reduce((a, b) -> a - b <= 0 ? a : b);
    }
}
