package dev.sugawa.serverunneedglobalip.core.stream;

import java.nio.ByteBuffer;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.LinkedHashSet;
import java.util.Optional;
import java.util.OptionalLong;

/**
 * Sending side. Splits data into DATA-sized segments, and holds and retransmits them until they are
 * acknowledged.
 */
final class SendBuffer {
    /** Payload size. */
    private final PathMtuProber prober;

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
        prober = new PathMtuProber(config.maxPayloadSize());
        retransmitNanos = config.retransmitTimeout().toNanos();
        acked = start;
        next = start;
        lastFastRetransmit = start - 1;
    }

    /** Splits the data and queues it for sending. */
    void write(ByteBuffer data, long nowNanos) {
        while (data.hasRemaining()) {
            if (prober.canProbe(data.remaining())) {
                writeProbe(take(data, prober.probeSize()), nowNanos);
            } else {
                send(append(data), nowNanos);
            }
        }
    }

    /**
     * Queues a DATAANDPROBE for sending. Its data is added to the segments waiting for an ACK,
     * split into the size used to retransmit it if it is dropped.
     */
    private void writeProbe(ByteBuffer payload, long nowNanos) {
        Segment probe = new Segment(next, payload.duplicate(), true);
        while (payload.hasRemaining()) {
            startTimeout(append(payload), nowNanos);
        }
        outgoing.add(probe);
        prober.sent(probe);
    }

    /**
     * Takes the amount for one DATA from the start of the data and adds it to the segments waiting
     * for an ACK.
     */
    private Segment append(ByteBuffer data) {
        int size = Math.min(data.remaining(), prober.confirmedSize());
        Segment segment = new Segment(next, take(data, size), false);
        next += size;
        unacked.add(segment);
        return segment;
    }

    /** Takes the given number of bytes from the start of the data. */
    private static ByteBuffer take(ByteBuffer data, int size) {
        ByteBuffer taken = data.slice(data.position(), size);
        data.position(data.position() + size);
        return taken;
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
        prober.acknowledge(position);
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

    /**
     * Retransmits the first missing segment without waiting, only once per position. If it was in a
     * probe, retransmits the whole contents of the probe.
     */
    private void fastRetransmit(long nowNanos) {
        if (unacked.isEmpty() || acked <= lastFastRetransmit) {
            return;
        }
        long end = prober.loseAt(acked).orElse(unacked.peek()).end();
        for (Segment segment : unacked) {
            if (segment.start() >= end) {
                return;
            }
            send(segment, nowNanos);
            lastFastRetransmit = segment.start();
        }
    }

    /**
     * Retransmits the segments past the retransmission timeout. If there are any, the first
     * unacknowledged segment is sent first regardless of its deadline.
     */
    void retransmitExpired(long nowNanos) {
        if (!hasExpired(nowNanos)) {
            return;
        }
        retransmit(unacked.getFirst(), nowNanos);
        while (hasExpired(nowNanos)) {
            retransmit(bySentTime.getFirst(), nowNanos);
        }
    }

    /** Returns whether any segment is past the retransmission timeout. */
    private boolean hasExpired(long nowNanos) {
        return !bySentTime.isEmpty()
                && nowNanos - bySentTime.getFirst().sentAtNanos() >= retransmitNanos;
    }

    /** Retransmits the segment. Ends probing if it is inside the probe. */
    private void retransmit(Segment segment, long nowNanos) {
        prober.loseAt(segment.start());
        send(segment, nowNanos);
    }

    /** Queues the segment for sending and restarts its retransmission timeout. */
    private void send(Segment segment, long nowNanos) {
        startTimeout(segment, nowNanos);
        outgoing.add(segment);
    }

    /** Restarts the retransmission timeout of the segment. */
    private void startTimeout(Segment segment, long nowNanos) {
        segment.markSent(nowNanos);
        bySentTime.remove(segment);
        bySentTime.add(segment);
    }

    /** Takes out one segment waiting to be sent. */
    Optional<Segment> poll() {
        return outgoing.isEmpty() ? Optional.empty() : Optional.of(outgoing.removeFirst());
    }

    /** Cancels everything waiting to be sent. */
    void cancelOutgoing() {
        outgoing.clear();
    }

    /** Returns the time of the next retransmission. */
    OptionalLong retransmitAt() {
        return bySentTime.isEmpty()
                ? OptionalLong.empty()
                : OptionalLong.of(bySentTime.getFirst().sentAtNanos() + retransmitNanos);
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
