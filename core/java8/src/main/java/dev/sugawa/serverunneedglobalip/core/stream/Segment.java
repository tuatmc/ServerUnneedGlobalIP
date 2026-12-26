package dev.sugawa.serverunneedglobalip.core.stream;

import java.nio.ByteBuffer;

/** Range sent in one DATA. */
final class Segment {
    /** Start position. */
    private long start;

    /** Data to send. */
    private final ByteBuffer payload;

    /** Time it was last sent. */
    private long sentAtNanos;

    /** Creates a range. */
    Segment(long start, ByteBuffer payload) {
        this.start = start;
        this.payload = payload;
    }

    /** Returns the start position. */
    long start() {
        return start;
    }

    /** Returns the position after the end. */
    long end() {
        return start + payload.remaining();
    }

    /** Returns a duplicate of the data to send. */
    ByteBuffer payload() {
        return payload.duplicate();
    }

    /** Returns the time it was last sent. */
    long sentAtNanos() {
        return sentAtNanos;
    }

    /** Records the time it was sent. */
    void markSent(long nowNanos) {
        sentAtNanos = nowNanos;
    }

    /** Removes everything before the given position. */
    void trimBefore(long position) {
        payload.position(payload.position() + (int) (position - start));
        start = position;
    }
}
