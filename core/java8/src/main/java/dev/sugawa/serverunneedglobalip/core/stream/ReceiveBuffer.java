package dev.sugawa.serverunneedglobalip.core.stream;

import java.nio.ByteBuffer;
import java.util.ArrayDeque;
import java.util.Map;
import java.util.Optional;
import java.util.Queue;
import java.util.TreeMap;

/** Receiving side. Reorders DATA and removes duplicates to make contiguous data. */
final class ReceiveBuffer {
    /** Maximum number of bytes to hold. */
    private static final int MAX_BYTES = ReliableStream.MAX_BUFFERED_BYTES;

    /**
     * Maximum number of DATA packets to hold. Keeps the bookkeeping of small DATA from using up the
     * memory.
     */
    private static final int MAX_PIECES = 64 * 1024;

    /** DATA beyond the gap, in order of start position. */
    private final TreeMap<Long, ByteBuffer> held = new TreeMap<>();

    /** Contiguously received data waiting to be taken out. */
    private final Queue<ByteBuffer> ready = new ArrayDeque<>();

    /** Number of bytes in {@link #held}. */
    private int heldBytes;

    /** Number of bytes in {@link #ready}. */
    private int readyBytes;

    /** Next position to receive. */
    private long next;

    /** Whether a FIN has been received. */
    private boolean finReceived;

    /** Position the FIN points to. */
    private long finPosition;

    /** Whether to discard contiguous data. */
    private boolean discarding;

    /** Creates a buffer with the first position. */
    ReceiveBuffer(long start) {
        next = start;
    }

    /**
     * Accepts DATA.
     *
     * @return whether an ACK must be returned. False if the DATA was dropped for exceeding a limit
     *     or the FIN
     */
    boolean accept(int seqnum, ByteBuffer payload) {
        long start = StreamPosition.fromSeqnum(seqnum, next);
        long end = start + payload.remaining();
        if (finReceived && end > finPosition) {
            return false;
        }
        if (end <= next) {
            return true;
        }
        if (isReadyFull() || end - next > MAX_BYTES) {
            return false;
        }
        if (start > next) {
            return hold(start, payload);
        }
        deliver(start, payload);
        deliverHeld();
        return true;
    }

    /** Returns whether the data waiting to be taken out has reached the limit. */
    private boolean isReadyFull() {
        return !discarding && (readyBytes >= MAX_BYTES || ready.size() >= MAX_PIECES);
    }

    /** Holds DATA beyond the gap. Returns false if it would exceed the limit. */
    private boolean hold(long start, ByteBuffer payload) {
        Map.Entry<Long, ByteBuffer> previous = held.floorEntry(start);
        if (previous != null && endOf(previous) >= start + payload.remaining()) {
            return true;
        }
        if (held.size() >= MAX_PIECES || heldBytes + payload.remaining() > MAX_BYTES) {
            return false;
        }
        ByteBuffer replaced = held.put(start, payload);
        heldBytes += payload.remaining() - (replaced == null ? 0 : replaced.remaining());
        return true;
    }

    /** Returns the position after the end of the DATA. */
    private static long endOf(Map.Entry<Long, ByteBuffer> data) {
        return data.getKey() + data.getValue().remaining();
    }

    /** Moves the data whose gap has been filled to the data waiting to be taken out. */
    private void deliverHeld() {
        while (!held.isEmpty() && held.firstKey() <= next) {
            Map.Entry<Long, ByteBuffer> first = held.pollFirstEntry();
            heldBytes -= first.getValue().remaining();
            deliver(first.getKey(), first.getValue());
        }
    }

    /** Adds the payload, without the part already received, to the data waiting to be taken out. */
    private void deliver(long start, ByteBuffer payload) {
        int received = (int) (next - start);
        if (received >= payload.remaining()) {
            return;
        }
        ByteBuffer fresh = received == 0 ? payload : copyFrom(payload, received);
        next += fresh.remaining();
        if (!discarding) {
            readyBytes += fresh.remaining();
            ready.add(fresh);
        }
    }

    /**
     * Returns a copy without the leading bytes. Copied so that the original large array is not kept
     * in memory.
     */
    private static ByteBuffer copyFrom(ByteBuffer payload, int offset) {
        payload.position(payload.position() + offset);
        ByteBuffer copy = ByteBuffer.allocate(payload.remaining());
        copy.put(payload);
        copy.flip();
        return copy;
    }

    /** Takes out one piece of contiguous data. */
    Optional<ByteBuffer> poll() {
        Optional<ByteBuffer> data = Optional.ofNullable(ready.poll());
        data.ifPresent(buffer -> readyBytes -= buffer.remaining());
        return data;
    }

    /** Discards contiguous data from now on. The received position still advances. */
    void discardIncoming() {
        discarding = true;
    }

    /**
     * Accepts a FIN.
     *
     * @return false for a second or later FIN, or one that points before the received position
     */
    boolean acceptFin(int seqnum) {
        long position = StreamPosition.fromSeqnum(seqnum, next);
        if (finReceived || position < next) {
            return false;
        }
        finReceived = true;
        finPosition = position;
        return true;
    }

    /** Returns whether a FIN has been received. */
    boolean isFinReceived() {
        return finReceived;
    }

    /** Returns whether everything up to the FIN position has been received contiguously. */
    boolean isComplete() {
        return finReceived && next >= finPosition;
    }

    /** Returns whether there is a gap. */
    boolean hasGap() {
        return !held.isEmpty() || missingBytes() > 0;
    }

    /** Returns the number of bytes missing before the FIN position. */
    int missingBytes() {
        return finReceived ? (int) Math.max(0, finPosition - next) : 0;
    }

    /** Returns the next seqnum to receive. */
    int acknum() {
        return StreamPosition.toSeqnum(next);
    }
}
