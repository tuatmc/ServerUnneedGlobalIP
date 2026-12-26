package dev.sugawa.serverunneedglobalip.core.session;

import dev.sugawa.serverunneedglobalip.core.packet.Packet;
import dev.sugawa.serverunneedglobalip.core.stream.ReliableStream;
import java.io.Closeable;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.concurrent.locks.Condition;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.Supplier;

/**
 * Guards HELLO and the stream with one lock, and lets threads wait for changes. Never sends
 * packets, or reads or writes TCP, while holding the lock.
 */
final class SessionStream {
    /** Lock that guards all members. */
    private final ReentrantLock lock = new ReentrantLock();

    /** Signals changes to the waiting threads. */
    private final Condition changed = lock.newCondition();

    /** Establishment of the connection. */
    private final HelloHandshake handshake;

    /** Stream used after the connection is established. */
    private final ReliableStream stream;

    /** TCP connection being relayed. Null if there is none. */
    private Closeable tcp;

    /**
     * Whether sending is finished. Before the connection is established, this means that it was
     * canceled.
     */
    private boolean finishing;

    /** Whether the disconnection is complete and the remaining packets are also sent. */
    private boolean flushed;

    SessionStream(HelloHandshake handshake, ReliableStream stream) {
        this.handshake = handshake;
        this.stream = stream;
    }

    /** Runs the action while holding the lock. */
    private <T> T locked(Supplier<T> action) {
        lock.lock();
        try {
            return action.get();
        } finally {
            lock.unlock();
        }
    }

    /** Changes the state while holding the lock, and wakes the waiting threads. */
    private void change(Runnable action) {
        locked(() -> {
            action.run();
            changed.signalAll();
            return null;
        });
    }

    /** Handles a packet from the peer. */
    void receive(Packet packet) {
        change(() -> {
            if (stream.finished()) {
                return;
            }
            handshake.receive(packet);
            if (handshake.isEstablished()) {
                stream.receive(packet, System.nanoTime());
            }
        });
    }

    /** Does the work whose deadline has passed. */
    void advance() {
        change(() -> {
            if (!finishing) {
                handshake.advance(System.nanoTime());
            }
            stream.advance(System.nanoTime());
        });
    }

    /** Returns the time of the next {@link #advance} call. */
    OptionalLong nextDeadlineNanos() {
        return locked(() ->
                handshake.isEstablished() || finishing
                        ? stream.nextDeadlineNanos()
                        : handshake.nextDeadlineNanos());
    }

    /**
     * Takes one packet to send. If the disconnection is complete and there is none, treats
     * everything as sent.
     */
    Optional<Packet> pollPacket() {
        return locked(() -> {
            if (handshake.pollHello()) {
                return Optional.of(new Packet.Hello());
            }
            Optional<Packet> packet = stream.pollPacket();
            if (!packet.isPresent() && stream.finished() && !flushed) {
                flushed = true;
                changed.signalAll();
            }
            return packet;
        });
    }

    /** Waits until the connection is established or fails. */
    void awaitEstablished() throws HelloTimeoutException, IOException {
        locked(() -> {
            while (handshake.isWaiting() && !finishing) {
                changed.awaitUninterruptibly();
            }
            return null;
        });
        if (locked(handshake::isExpired)) {
            throw new HelloTimeoutException("No HELLO arrived from the peer");
        }
        if (!locked(handshake::isEstablished)) {
            throw new IOException("Connection establishment was canceled");
        }
    }

    /**
     * Waits until the unacknowledged data is below the limit, then sends the data. Drops the data
     * after sending is finished.
     */
    void write(ByteBuffer data) {
        locked(() -> {
            while (stream.unackedBytes() >= ReliableStream.MAX_BUFFERED_BYTES && !isEnded()) {
                changed.awaitUninterruptibly();
            }
            stream.write(data, System.nanoTime());
            return null;
        });
    }

    /**
     * Waits for received data and takes it. Empty if the disconnection is complete and no data
     * remains.
     */
    Optional<ByteBuffer> read() {
        return locked(() -> {
            Optional<ByteBuffer> data = stream.pollData();
            while (!data.isPresent() && !flushed) {
                changed.awaitUninterruptibly();
                data = stream.pollData();
            }
            return data;
        });
    }

    /** Finishes sending. */
    void finish() {
        change(this::finishLocked);
    }

    /** Finishes sending. The caller holds the lock. */
    private void finishLocked() {
        finishing = true;
        stream.finish(System.nanoTime());
    }

    /**
     * Finishes sending if there is no TCP connection. If there is one, returns false and does
     * nothing.
     */
    boolean finishUnlessAttached() {
        return locked(() -> {
            if (tcp != null) {
                return false;
            }
            finishLocked();
            changed.signalAll();
            return true;
        });
    }

    /**
     * Attaches the TCP connection. Accepts it even if the peer has already disconnected, so that
     * the received data can be passed on. Returns false if sending is finished.
     */
    boolean attach(Closeable connection) {
        return locked(() -> {
            if (finishing) {
                return false;
            }
            tcp = connection;
            return true;
        });
    }

    /** Returns the attached TCP connection. */
    Optional<Closeable> attached() {
        return locked(() -> Optional.ofNullable(tcp));
    }

    /**
     * Returns whether the disconnection completed with no TCP connection to relay and no later
     * {@link #attach} can succeed.
     */
    boolean isAbandoned() {
        return locked(() -> flushed && finishing && tcp == null);
    }

    /** Returns whether nothing more can be sent. */
    private boolean isEnded() {
        return finishing || stream.finished();
    }

    /**
     * Returns the number of bytes that did not arrive within the time limit after the FIN of the
     * peer.
     */
    int missingBytes() {
        return locked(stream::missingBytes);
    }

    /** Returns whether the session was aborted because the ACKs did not advance. */
    boolean stalled() {
        return locked(stream::stalled);
    }
}
