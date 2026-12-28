package dev.sugawa.serverunneedglobalip.core.srvus;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

/**
 * Tests that the tunnel reconnects after a disconnect, but not after a stop or a host key mismatch.
 */
class SrvUsTunnelTest {
    private static final SrvUsAddresses FIRST = new SrvUsAddresses(Arrays.asList("first.srv.us"));

    private static final SrvUsAddresses SECOND = new SrvUsAddresses(Arrays.asList("second.srv.us"));

    /** Recorded notifications. */
    private final BlockingQueue<String> events = new LinkedBlockingQueue<>();

    /** Connections on which open was called. */
    private final BlockingQueue<FakeConnection> opening = new LinkedBlockingQueue<>();

    private final AtomicInteger connections = new AtomicInteger();

    private final SrvUsTunnel tunnel =
            new SrvUsTunnel(
                    () -> {
                        connections.incrementAndGet();
                        return new FakeConnection();
                    },
                    new ReconnectPolicy(Duration.ofMillis(1), Duration.ofMillis(1)),
                    new RecordingListener());

    @AfterEach
    void tearDown() {
        tunnel.close();
    }

    @Test
    void reconnectsAndReportsOnlyChanges() throws Exception {
        tunnel.start();
        opening.take().fail(new SrvUsException("down"));
        opening.take().fail(new SrvUsException("still down"));
        assertEquals("disconnected: down", events.take());

        FakeConnection first = opening.take();
        first.succeed(FIRST);
        assertEquals("published: " + FIRST.hosts(), events.take());
        first.close();
        assertEquals("disconnected: The connection was lost", events.take());

        FakeConnection again = opening.take();
        again.succeed(FIRST);
        assertEquals("reconnected", events.take());
        again.close();
        assertEquals("disconnected: The connection was lost", events.take());

        opening.take().succeed(SECOND);
        assertEquals("published: " + SECOND.hosts(), events.take());
    }

    @Test
    void stopsOnHostKeyMismatch() throws Exception {
        tunnel.start();
        FakeConnection connection = opening.take();
        connection.fail(new HostKeyMismatchException("changed"));

        assertEquals("mismatch: changed", events.take());
        connection.thread.join();
        assertEquals(1, connections.get());
    }

    @Test
    void closeAbortsConnectingAndEndsThread() throws Exception {
        tunnel.start();
        FakeConnection connection = opening.take();

        tunnel.close();
        connection.thread.join();
        assertEquals(1, connections.get());
        assertFalse(connection.isOpen());
        assertEquals(Arrays.asList(), new ArrayList<>(events));
    }

    /** Connection whose result the test decides. */
    private final class FakeConnection implements SrvUsConnection {
        private final CompletableFuture<SrvUsAddresses> result = new CompletableFuture<>();

        private final CompletableFuture<Void> closed = new CompletableFuture<>();

        /** Thread that called open. */
        private volatile Thread thread;

        @Override
        public SrvUsAddresses open() throws SrvUsException {
            thread = Thread.currentThread();
            opening.add(this);
            try {
                return result.join();
            } catch (CompletionException e) {
                throw (SrvUsException) e.getCause();
            }
        }

        @Override
        public void awaitDisconnected() {
            closed.join();
        }

        @Override
        public void close() {
            fail(new SrvUsException("closed"));
            closed.complete(null);
        }

        void succeed(SrvUsAddresses addresses) {
            result.complete(addresses);
        }

        void fail(SrvUsException cause) {
            result.completeExceptionally(cause);
        }

        boolean isOpen() {
            return !closed.isDone();
        }
    }

    /** Records notifications as strings. */
    private final class RecordingListener implements SrvUsListener {
        @Override
        public void onPublished(SrvUsAddresses addresses) {
            events.add("published: " + addresses.hosts());
        }

        @Override
        public void onReconnected() {
            events.add("reconnected");
        }

        @Override
        public void onDisconnected(SrvUsException cause) {
            events.add("disconnected: " + cause.getMessage());
        }

        @Override
        public void onHostKeyMismatch(SrvUsException cause) {
            events.add("mismatch: " + cause.getMessage());
        }
    }
}
