package dev.sugawa.serverunneedglobalip.core.stream;

import java.nio.ByteBuffer;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.Optional;
import java.util.OptionalLong;

/**
 * Sending side. Splits data into DATA-sized segments, and holds and retransmits them until they are
 * acknowledged.
 */
final class SendBuffer {
    /** Maximum number of payload bytes in one DATA. Assumed to get through on any path. */
    private static final int PAYLOAD_SIZE = 1200;

    /** Retransmission timeout. */
    private final long retransmitNanos;

    /** Segments waiting for an ACK, in order of position. */
    private final Deque<Segment> unacked = new ArrayDeque<>();

    /** Segments waiting for an ACK, in order of the time they were sent. */
    private final LinkedHashSet<Segment> bySentTime = new LinkedHashSet<>();

    /** Segments waiting to be taken out. */
    private final LinkedHashSet<Segment> outgoing = new LinkedHashSet<>();

    /** Acknowledged position. */
    private long acked;

    /** Next position to write. */
    private long next;

    /** Last position that was fast retransmitted. */
    private long lastFastRetransmit;

    /** Creates a buffer with the first position. */
    SendBuffer(StreamConfig config, long start) {
        retransmitNanos = config.retransmitTimeout().toNanos();
        acked = start;
        next = start;
        lastFastRetransmit = start - 1;
    }

    /** Splits the data and queues it for sending. */
    void write(ByteBuffer data, long nowNanos) {
        while (data.hasRemaining()) {
            send(append(data), nowNanos);
        }
    }

    /**
     * Takes the amount for one DATA from the start of the data and adds it to the segments waiting
     * for an ACK.
     */
    private Segment append(ByteBuffer data) {
        int size = Math.min(data.remaining(), PAYLOAD_SIZE);
        Segment segment = new Segment(next, take(data, size));
        next += size;
        unacked.add(segment);
        return segment;
    }

    /** Takes the given number of bytes from the start of the data. */
    private static ByteBuffer take(ByteBuffer data, int size) {
        ByteBuffer taken = data.duplicate();
        taken.limit(taken.position() + size);
        data.position(taken.limit());
        return taken.slice();
    }

    /**
     * Applies the peer's acknum. Ignores positions that have not been sent and old positions.
     *
     * @return whether the acknowledged position advanced
     */
    boolean acknowledge(int acknum, boolean gap, long nowNanos) {
        long position = StreamPosition.fromSeqnum(acknum, acked);
        if (position < acked || position > next) {
            return false;
        }
        boolean progressed = position > acked;
        releaseBefore(position);
        if (gap) {
            fastRetransmit(nowNanos);
        }
        return progressed;
    }

    /** Releases everything before the given position. */
    private void releaseBefore(long position) {
        acked = position;
        while (!unacked.isEmpty() && unacked.peek().end() <= position) {
            Segment released = unacked.remove();
            bySentTime.remove(released);
            outgoing.remove(released);
        }
        if (!unacked.isEmpty() && unacked.peek().start() < position) {
            unacked.peek().trimBefore(position);
        }
    }

    /** Retransmits the first missing segment without waiting, only once per position. */
    private void fastRetransmit(long nowNanos) {
        if (unacked.isEmpty() || acked <= lastFastRetransmit) {
            return;
        }
        send(unacked.peek(), nowNanos);
        lastFastRetransmit = unacked.peek().start();
    }

    /**
     * Retransmits the segments past the retransmission timeout. If there are any, the first
     * unacknowledged segment is sent first regardless of its deadline.
     */
    void retransmitExpired(long nowNanos) {
        if (!hasExpired(nowNanos)) {
            return;
        }
        send(unacked.getFirst(), nowNanos);
        while (hasExpired(nowNanos)) {
            send(leastRecentlySent(), nowNanos);
        }
    }

    /** Returns whether any segment is past the retransmission timeout. */
    private boolean hasExpired(long nowNanos) {
        return !bySentTime.isEmpty()
                && nowNanos - leastRecentlySent().sentAtNanos() >= retransmitNanos;
    }

    /** Returns the segment that was sent the longest time ago. There must be one. */
    private Segment leastRecentlySent() {
        return bySentTime.iterator().next();
    }

    /** Queues the segment for sending and restarts its retransmission timeout. */
    private void send(Segment segment, long nowNanos) {
        segment.markSent(nowNanos);
        bySentTime.remove(segment);
        bySentTime.add(segment);
        outgoing.add(segment);
    }

    /** Takes out one segment waiting to be sent. */
    Optional<Segment> poll() {
        Iterator<Segment> waiting = outgoing.iterator();
        if (!waiting.hasNext()) {
            return Optional.empty();
        }
        Segment first = waiting.next();
        waiting.remove();
        return Optional.of(first);
    }

    /** Cancels everything waiting to be sent. */
    void cancelOutgoing() {
        outgoing.clear();
    }

    /** Returns the time of the next retransmission. */
    OptionalLong retransmitAt() {
        return bySentTime.isEmpty()
                ? OptionalLong.empty()
                : OptionalLong.of(leastRecentlySent().sentAtNanos() + retransmitNanos);
    }

    /** Returns the number of bytes waiting for an ACK. */
    int unackedBytes() {
        return (int) (next - acked);
    }

    /** Returns the seqnum after the written data. */
    int endSeqnum() {
        return StreamPosition.toSeqnum(next);
    }
}
