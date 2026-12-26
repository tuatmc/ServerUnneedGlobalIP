package dev.sugawa.serverunneedglobalip.core.stream;

import dev.sugawa.serverunneedglobalip.core.packet.Packet;
import java.nio.ByteBuffer;
import java.util.Optional;
import java.util.OptionalLong;

/**
 * Bidirectional stream with retransmission. Has no threads, timers, or locks.
 *
 * <p>Times passed in must have the same properties as {@link System#nanoTime()}. After every
 * operation, check {@link #pollPacket()}, {@link #pollData()}, and {@link #nextDeadlineNanos()}.
 */
public final class ReliableStream {
    /** Maximum number of bytes to hold, for unacknowledged data and for received data each. */
    public static final int MAX_BUFFERED_BYTES = 8 * 1024 * 1024;

    /** Sending side. */
    private final SendBuffer sender;

    /** Receiving side. */
    private final ReceiveBuffer receiver;

    /** Timing of ACKs. */
    private final AckTimer ackTimer;

    /** Detection of ACKs that do not advance. */
    private final StallDetector stallDetector = new StallDetector();

    /** Progress of closing. */
    private final CloseState closeState;

    /**
     * Creates a stream.
     *
     * @param config settings
     */
    public ReliableStream(StreamConfig config) {
        this(config, 0);
    }

    /** Creates a stream with the first seqnum of both directions. */
    ReliableStream(StreamConfig config, int firstSeqnum) {
        long start = Integer.toUnsignedLong(firstSeqnum);
        sender = new SendBuffer(config, start);
        receiver = new ReceiveBuffer(start);
        ackTimer = new AckTimer(config.ackDelay().toNanos());
        closeState = new CloseState(config.retransmitTimeout().toNanos());
    }

    /**
     * Sends data. Ignored after {@link #finish}.
     *
     * @param data data to send. Must not be modified afterwards
     * @param nowNanos current time
     */
    public void write(ByteBuffer data, long nowNanos) {
        if (closeState.isFinishing() || finished()) {
            return;
        }
        sender.write(data, nowNanos);
        stallDetector.update(sender.unackedBytes(), false, nowNanos);
    }

    /**
     * Processes a packet from the peer. Ignores packets that point to an invalid position.
     *
     * @param packet received packet
     * @param nowNanos current time
     */
    public void receive(Packet packet, long nowNanos) {
        if (finished()) {
            return;
        }
        packet.accept(new Receipt(nowNanos));
        completeIfClosed();
    }

    /** Applies the peer's acknum. */
    private void receiveAcknum(int acknum, boolean gap, long nowNanos) {
        boolean progressed = sender.acknowledge(acknum, gap, nowNanos);
        if (!closeState.isFinishing()) {
            stallDetector.update(sender.unackedBytes(), progressed, nowNanos);
        }
    }

    /** Receives DATA and schedules an ACK. */
    private void receiveData(Packet.Data data, long nowNanos) {
        if (receiver.accept(data.seqnum(), data.payload())) {
            scheduleAck(nowNanos);
        }
    }

    /** Receives a FIN and sets the limit on waiting for the gap to be filled. */
    private void receiveFin(Packet.Fin fin, long nowNanos) {
        if (receiver.acceptFin(fin.seqnum())) {
            closeState.startLimit(nowNanos);
            scheduleAck(nowNanos);
        }
    }

    /** Schedules an ACK. Does not wait if all data from the peer has arrived. */
    private void scheduleAck(long nowNanos) {
        if (receiver.isComplete()) {
            ackTimer.sendNow();
        } else {
            ackTimer.schedule(nowNanos);
        }
    }

    /** Decides whether the stream may be discarded without waiting for the limit. */
    private void completeIfClosed() {
        boolean nothingToSend = sender.unackedBytes() == 0 || receiver.isFinReceived();
        if (receiver.isComplete() || closeState.isFinishing() && nothingToSend) {
            closeState.complete();
        }
    }

    /**
     * Performs the retransmissions, ACKs, and aborts whose deadline has passed.
     *
     * @param nowNanos current time
     */
    public void advance(long nowNanos) {
        if (finished()) {
            return;
        }
        if (closeState.isLimitReached(nowNanos)) {
            closeState.expire(receiver.missingBytes());
        } else if (stallDetector.isStalled(nowNanos)) {
            sender.cancelOutgoing();
            closeState.stall();
        } else {
            sender.retransmitExpired(nowNanos);
            ackTimer.advance(nowNanos);
        }
    }

    /**
     * Ends sending, and sends a FIN after the remaining DATA. DATA that arrives later is discarded.
     * Ignored from the second call on.
     *
     * @param nowNanos current time
     */
    public void finish(long nowNanos) {
        if (closeState.isFinishing() || finished()) {
            return;
        }
        closeState.startFinishing(nowNanos);
        stallDetector.stop();
        receiver.discardIncoming();
        completeIfClosed();
    }

    /**
     * Takes out one packet to send. Still returns the rest after {@link #finished()}.
     *
     * @return packet to send, or empty if there is none
     */
    public Optional<Packet> pollPacket() {
        Optional<Segment> segment = sender.poll();
        if (segment.isPresent()) {
            ackTimer.acknumSent();
            return segment.map(this::toData);
        }
        if (ackTimer.isDue()) {
            ackTimer.acknumSent();
            return Optional.of(new Packet.Ack(receiver.acknum(), receiver.hasGap()));
        }
        return closeState.pollFin()
                ? Optional.of(new Packet.Fin(sender.endSeqnum()))
                : Optional.empty();
    }

    /** Converts the segment to DATA that carries the latest acknum. */
    private Packet toData(Segment segment) {
        return new Packet.Data(
                StreamPosition.toSeqnum(segment.start()),
                receiver.acknum(),
                receiver.hasGap(),
                segment.payload());
    }

    /**
     * Takes out one piece of contiguously received data. Still returns the rest after {@link
     * #finished()}.
     *
     * @return received data, or empty if there is none
     */
    public Optional<ByteBuffer> pollData() {
        return receiver.poll();
    }

    /**
     * Returns the next time to call {@link #advance}.
     *
     * @return time, or empty if nothing is scheduled
     */
    public OptionalLong nextDeadlineNanos() {
        return finished()
                ? OptionalLong.empty()
                : Deadline.earliest(
                        sender.retransmitAt(),
                        ackTimer.at(),
                        stallDetector.at(),
                        closeState.limitAt());
    }

    /**
     * Returns the number of unacknowledged bytes.
     *
     * @return number of bytes. Hold back {@link #write} while it is at least {@link
     *     #MAX_BUFFERED_BYTES}
     */
    public int unackedBytes() {
        return sender.unackedBytes();
    }

    /**
     * Returns whether the stream may be discarded.
     *
     * @return true if closing has completed or the stream was aborted
     */
    public boolean finished() {
        return closeState.isFinished();
    }

    /**
     * Returns the number of bytes that still had not arrived when the limit after the peer's FIN
     * passed.
     *
     * @return normally 0
     */
    public int missingBytes() {
        return closeState.missingBytes();
    }

    /**
     * Returns whether the stream was aborted because the ACKs did not advance while the
     * unacknowledged data was at its limit.
     *
     * @return true if aborted, together with {@link #finished()}
     */
    public boolean stalled() {
        return closeState.isStalled();
    }

    /** Processes each packet type received at the given time. */
    private final class Receipt implements Packet.Visitor<Void> {
        /** Time of the receipt. */
        private final long nowNanos;

        Receipt(long nowNanos) {
            this.nowNanos = nowNanos;
        }

        @Override
        public Void visitHello(Packet.Hello hello) {
            return null;
        }

        @Override
        public Void visitData(Packet.Data data) {
            receiveAcknum(data.acknum(), data.gap(), nowNanos);
            receiveData(data, nowNanos);
            return null;
        }

        @Override
        public Void visitAck(Packet.Ack ack) {
            receiveAcknum(ack.acknum(), ack.gap(), nowNanos);
            return null;
        }

        @Override
        public Void visitFin(Packet.Fin fin) {
            receiveFin(fin, nowNanos);
            return null;
        }
    }
}
