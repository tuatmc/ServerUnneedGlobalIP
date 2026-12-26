package dev.sugawa.serverunneedglobalip.core.srvus;

import dev.sugawa.serverunneedglobalip.core.DaemonThreads;
import java.io.Closeable;
import java.nio.file.Path;
import java.time.Duration;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

/**
 * Tunnel that keeps the HTTP listener exposed through srv.us. Reconnects when disconnected. Each
 * instance can be started only once.
 */
public final class SrvUsTunnel implements Closeable {
    /** Factory of connections. */
    private final Supplier<? extends SrvUsConnection> connector;

    /** Delay before reconnecting. */
    private final ReconnectPolicy policy;

    /** Receiver of the notifications. */
    private final SrvUsListener listener;

    /** Thread that connects and reconnects. */
    private final Thread thread = DaemonThreads.create("sug-srvus", this::run);

    /** Latch that reaches 0 when closed. */
    private final CountDownLatch closed = new CountDownLatch(1);

    /** Current connection. Null before starting. */
    private SrvUsConnection current;

    /** Last reported addresses. Null if never connected. */
    private SrvUsAddresses published;

    /** Whether the disconnection has already been reported. */
    private boolean disconnectionReported;

    SrvUsTunnel(
            Supplier<? extends SrvUsConnection> connector,
            ReconnectPolicy policy,
            SrvUsListener listener) {
        this.connector = connector;
        this.policy = policy;
        this.listener = listener;
    }

    /**
     * Reads the key and prepares the host key file. Does not connect yet.
     *
     * @param gameDirectory Minecraft game directory
     * @param key key used for the connection
     * @param user configured GITHUBLAB_USER. May be empty
     * @param httpPort HTTP port on {@code 127.0.0.1} to expose
     * @param listener receiver of the notifications
     * @return tunnel that has not been started
     * @throws SrvUsException if the host key file cannot be used. The message says what to do
     */
    public static SrvUsTunnel create(
            Path gameDirectory, SshKey key, String user, int httpPort, SrvUsListener listener)
            throws SrvUsException {
        Path knownHosts =
                gameDirectory
                        .toAbsolutePath()
                        .resolve(SshKeyStore.DEFAULT_DIRECTORY + "known_hosts")
                        .normalize();
        return new SrvUsTunnel(
                SshConnector.create(knownHosts, key, user, httpPort),
                ReconnectPolicy.DEFAULT,
                listener);
    }

    /** Starts connecting on another thread. Does not wait for the connection. */
    public void start() {
        thread.start();
    }

    /** Disconnects and stops reconnecting. Does not block. */
    @Override
    public synchronized void close() {
        closed.countDown();
        if (current != null) {
            current.close();
        }
    }

    /** Keeps connecting until closed or until the host key does not match. */
    private void run() {
        Duration delay = Duration.ZERO;
        try {
            do {
                delay = policy.nextDelay(delay, connectOnce());
            } while (!awaitClosed(delay));
        } catch (HostKeyMismatchException e) {
            if (!isClosed()) {
                listener.onHostKeyMismatch(e);
            }
        }
    }

    /**
     * Connects once and waits until disconnected. Returns how long the HTTP listener was exposed.
     */
    private Duration connectOnce() throws HostKeyMismatchException {
        try (SrvUsConnection connection = connector.get()) {
            if (!use(connection)) {
                return Duration.ZERO;
            }
            SrvUsAddresses addresses = connection.open();
            long openedAt = System.nanoTime();
            reportConnected(addresses);
            connection.awaitDisconnected();
            reportDisconnected(new SrvUsException("The connection was lost"));
            return Duration.ofNanos(System.nanoTime() - openedAt);
        } catch (HostKeyMismatchException e) {
            throw e;
        } catch (SrvUsException e) {
            reportDisconnected(e);
            return Duration.ZERO;
        }
    }

    /** Lets {@link #close} disconnect the connection. Returns false if already closed. */
    private synchronized boolean use(SrvUsConnection connection) {
        current = connection;
        return !isClosed();
    }

    /** Reports the connection unless closing. */
    private void reportConnected(SrvUsAddresses addresses) {
        disconnectionReported = false;
        if (isClosed()) {
            return;
        }
        if (addresses.equals(published)) {
            listener.onReconnected();
        } else {
            published = addresses;
            listener.onPublished(addresses);
        }
    }

    /** Reports a lost or failed connection, only the first time and unless closing. */
    private void reportDisconnected(SrvUsException cause) {
        if (!disconnectionReported && !isClosed()) {
            disconnectionReported = true;
            listener.onDisconnected(cause);
        }
    }

    /** Returns whether this is closed. */
    private boolean isClosed() {
        return closed.getCount() == 0;
    }

    /**
     * Waits until closed or until the delay passes. Returns true if closed. Interrupts are not used
     * for stopping, and jsch may send one late, so they are ignored and the wait resumes.
     */
    private boolean awaitClosed(Duration delay) {
        long deadline = System.nanoTime() + delay.toNanos();
        while (true) {
            try {
                return closed.await(deadline - System.nanoTime(), TimeUnit.NANOSECONDS);
            } catch (InterruptedException e) {
                // Wait again
            }
        }
    }
}
