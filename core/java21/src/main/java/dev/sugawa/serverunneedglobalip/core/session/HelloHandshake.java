package dev.sugawa.serverunneedglobalip.core.session;

import dev.sugawa.serverunneedglobalip.core.packet.Packet;
import java.time.Duration;
import java.util.OptionalLong;

/**
 * Decides when to send HELLO and whether the connection is established. Has no threads, timers or
 * locks.
 */
final class HelloHandshake {
    /**
     * Lower limit of the send interval. Prevents constant sending even if the configured count is
     * extremely large.
     */
    private static final long MIN_INTERVAL_NANOS = Duration.ofMillis(50).toNanos();

    /** Own role. */
    private final Role role;

    /** Send interval. */
    private final long intervalNanos;

    /** Time to give up on establishing the connection. */
    private final long expiresAtNanos;

    /** Time of the next send. */
    private long nextSendAtNanos;

    /** Remaining number of HELLOs to send before the connection is established. */
    private int remainingCount;

    /**
     * Remaining number of replies to received HELLOs. Ends the exchange of replies when a server is
     * connected to another server or to itself.
     */
    private long remainingReplies;

    /** Whether a HELLO is waiting to be sent. */
    private boolean helloPending;

    /** Progress. */
    private State state = State.WAITING;

    /** Creates a handshake. {@link #advance} sends the first HELLO immediately. */
    HelloHandshake(Role role, Duration timeout, int count, long nowNanos) {
        this.role = role;
        intervalNanos = Math.max(timeout.toNanos() / count, MIN_INTERVAL_NANOS);
        expiresAtNanos = nowNanos + timeout.toNanos();
        nextSendAtNanos = nowNanos;
        remainingCount = count;
        remainingReplies = maxHellosFromClient(count);
    }

    /**
     * Returns the maximum number of HELLOs that a client sends. This is the count before the
     * connection is established, plus one when it is established.
     */
    private static long maxHellosFromClient(int count) {
        return count + 1L;
    }

    /**
     * Handles a packet from the peer. Before the connection is established, any type of packet
     * establishes it like a HELLO.
     */
    void receive(Packet packet) {
        if (state == State.EXPIRED) {
            return;
        }
        boolean justEstablished = isWaiting();
        state = State.ESTABLISHED;
        helloPending |= role == Role.SERVER ? acceptsReplyTo(packet) : justEstablished;
    }

    /**
     * Returns whether this is a HELLO that the server should reply to. Uses up one of the remaining
     * replies.
     */
    private boolean acceptsReplyTo(Packet packet) {
        return packet instanceof Packet.Hello && remainingReplies-- > 0;
    }

    /** Marks a HELLO as waiting to be sent when its time comes, and gives up after the timeout. */
    void advance(long nowNanos) {
        if (!isWaiting()) {
            return;
        }
        if (nowNanos - expiresAtNanos >= 0) {
            state = State.EXPIRED;
            helloPending = false;
        } else if (remainingCount > 0 && nowNanos - nextSendAtNanos >= 0) {
            helloPending = true;
            remainingCount--;
            nextSendAtNanos = nowNanos + intervalNanos;
        }
    }

    /** Takes the HELLO if one is waiting to be sent. */
    boolean pollHello() {
        boolean pending = helloPending;
        helloPending = false;
        return pending;
    }

    /**
     * Returns the time of the next {@link #advance} call. Empty if not waiting for the connection
     * to be established.
     */
    OptionalLong nextDeadlineNanos() {
        if (!isWaiting()) {
            return OptionalLong.empty();
        }
        boolean sendsAgain = remainingCount > 0 && nextSendAtNanos - expiresAtNanos < 0;
        return OptionalLong.of(sendsAgain ? nextSendAtNanos : expiresAtNanos);
    }

    /** Returns whether this is waiting for the connection to be established. */
    boolean isWaiting() {
        return state == State.WAITING;
    }

    /** Returns whether the connection with the peer is established. */
    boolean isEstablished() {
        return state == State.ESTABLISHED;
    }

    /** Returns whether the timeout has passed. */
    boolean isExpired() {
        return state == State.EXPIRED;
    }

    /** Progress. */
    private enum State {
        /** Waiting for a packet from the peer. */
        WAITING,
        /** Established. */
        ESTABLISHED,
        /** Gave up. */
        EXPIRED
    }
}
