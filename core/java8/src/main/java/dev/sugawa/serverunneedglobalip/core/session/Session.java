package dev.sugawa.serverunneedglobalip.core.session;

import dev.sugawa.serverunneedglobalip.core.DaemonThreads;
import dev.sugawa.serverunneedglobalip.core.packet.Packet;
import dev.sugawa.serverunneedglobalip.core.udp.UdpEndpoint;
import java.io.Closeable;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ScheduledExecutorService;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * Connection with one peer. The TCP relay uses the public methods other than {@link #onClose} and
 * {@link #peer}.
 */
public final class Session {
    /** Logger. */
    private static final Logger LOGGER = LogManager.getLogger(Session.class);

    /** UDP address of the peer. */
    private final InetSocketAddress peer;

    /** State of HELLO and the data. */
    private final SessionStream stream;

    /** Handles deadlines and sending. */
    private final SessionPump pump;

    /** Registry to remove this session from when it is discarded. */
    private final SessionRegistry registry;

    /** Callbacks to run after the session is discarded. Null once it is discarded. */
    private List<Runnable> closeListeners = new ArrayList<>();

    Session(
            InetSocketAddress peer,
            SessionStream stream,
            SessionRegistry registry,
            UdpEndpoint endpoint,
            ScheduledExecutorService timer) {
        this.peer = peer;
        this.stream = stream;
        this.registry = registry;
        pump = new SessionPump(timer, endpoint, peer, stream, this::releaseInNewThread);
    }

    /** Returns the actual source address of the peer. */
    public InetSocketAddress peer() {
        return peer;
    }

    /**
     * Adds a callback to run once, outside the lock, after the session is discarded. Runs it
     * immediately if the session is already discarded.
     */
    public void onClose(Runnable listener) {
        synchronized (this) {
            if (closeListeners != null) {
                closeListeners.add(listener);
                return;
            }
        }
        listener.run();
    }

    /** Sends HELLO and waits until the connection is established or fails. */
    void establish() throws HelloTimeoutException, IOException {
        pump.request();
        stream.awaitEstablished();
    }

    /** Receives a packet from the receive thread. */
    void receive(Packet packet) {
        stream.receive(packet);
        pump.request();
    }

    /**
     * Attaches the TCP connection to relay. Returns false after {@link #finish}. If this returns
     * true, call {@link #release} at the end.
     */
    public boolean attach(Closeable tcp) {
        return stream.attach(tcp);
    }

    /**
     * Sends data. Waits while the unacknowledged data is at the limit. Do not modify the data after
     * passing it.
     */
    public void write(ByteBuffer data) {
        stream.write(data);
        pump.request();
    }

    /**
     * Waits for received data and takes it. Empty if the disconnection is complete and no data
     * remains.
     */
    public Optional<ByteBuffer> read() {
        return stream.read();
    }

    /** Finishes sending and starts the disconnection. Later calls are ignored. */
    public void finish() {
        stream.finish();
        pump.request();
    }

    /**
     * Finishes sending if there is no TCP connection. If there is one, returns false and does
     * nothing.
     */
    boolean finishUnlessAttached() {
        boolean finished = stream.finishUnlessAttached();
        pump.request();
        return finished;
    }

    /** Closes the attached TCP connection to end the threads blocked on reading or writing. */
    void closeTcp() {
        Optional<Closeable> tcp = stream.attached();
        if (!tcp.isPresent()) {
            return;
        }
        try {
            tcp.get().close();
        } catch (IOException e) {
            LOGGER.warn("Failed to close the TCP connection", e);
        }
    }

    /**
     * Removes the session from the registry and runs the {@link #onClose} callbacks. Call this
     * after closing TCP. Later calls are ignored.
     */
    public void release() {
        List<Runnable> listeners;
        synchronized (this) {
            if (closeListeners == null) {
                return;
            }
            listeners = closeListeners;
            closeListeners = null;
        }
        warnIfIncomplete();
        registry.remove(this);
        listeners.forEach(this::runSafely);
    }

    /**
     * Discards the session in another thread, so that the timer does not stop even if a callback
     * waits for other sessions to end.
     */
    private void releaseInNewThread() {
        DaemonThreads.start("sug-session-release", this::release);
    }

    /** Logs a warning if some data was not delivered. */
    private void warnIfIncomplete() {
        if (stream.missingBytes() > 0) {
            LOGGER.warn("Disconnected with the last {} bytes not received", stream.missingBytes());
        }
        if (stream.stalled()) {
            LOGGER.warn("Disconnected because the peer is not responding");
        }
    }

    /** Runs a callback without letting its failure stop the rest. */
    private void runSafely(Runnable listener) {
        try {
            listener.run();
        } catch (RuntimeException e) {
            LOGGER.error("Failed to run a handler after the disconnection", e);
        }
    }
}
