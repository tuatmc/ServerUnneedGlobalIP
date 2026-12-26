package dev.sugawa.serverunneedglobalip.core.srvus;

import java.io.ByteArrayOutputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * Output of the srv.us shell. Reads only the line with the exposed addresses and discards the rest.
 * Written by the SSH receive thread, and closed on disconnection.
 */
final class ShellOutput extends OutputStream {
    /** Maximum amount to read before the line with the exposed addresses ends. */
    static final int MAX_BYTES = 1024;

    /** Line being read. */
    private final ByteArrayOutputStream line = new ByteArrayOutputStream();

    /** Exposed addresses. Empty if they could not be received. */
    private final CompletableFuture<Optional<SrvUsAddresses>> addresses = new CompletableFuture<>();

    /** Future that completes when this is closed. */
    private final CompletableFuture<Void> closed = new CompletableFuture<>();

    /** Amount read. */
    private int received;

    /** Reads one byte. */
    @Override
    public void write(int value) {
        if (addresses.isDone()) {
            return;
        }
        received++;
        if (value == '\n') {
            SrvUsAddresses.parse(new String(line.toByteArray(), StandardCharsets.ISO_8859_1))
                    .ifPresent(found -> addresses.complete(Optional.of(found)));
            line.reset();
        } else {
            line.write(value);
        }
        if (received == MAX_BYTES) {
            addresses.complete(Optional.empty());
        }
    }

    /** Tells the waiting threads about the disconnection. */
    @Override
    public void close() {
        addresses.complete(Optional.empty());
        closed.complete(null);
    }

    /** Waits up to {@code timeout} until the addresses are received. */
    SrvUsAddresses awaitAddresses(Duration timeout) throws SrvUsException {
        completeAfter(timeout);
        return addresses
                .join()
                .orElseThrow(() -> new SrvUsException("Did not receive the address from srv.us"));
    }

    /**
     * Waits until the addresses are decided, and decides that there are none after {@code timeout}.
     * jsch may interrupt this thread late, so interrupts do not end the wait.
     */
    private void completeAfter(Duration timeout) {
        long deadline = System.nanoTime() + timeout.toNanos();
        boolean interrupted = false;
        while (!addresses.isDone()) {
            try {
                addresses.get(deadline - System.nanoTime(), TimeUnit.NANOSECONDS);
            } catch (InterruptedException e) {
                interrupted = true;
            } catch (TimeoutException | ExecutionException e) {
                addresses.complete(Optional.empty());
            }
        }
        if (interrupted) {
            Thread.currentThread().interrupt();
        }
    }

    /** Waits until this is closed. */
    void awaitClosed() {
        closed.join();
    }
}
