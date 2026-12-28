package dev.sugawa.serverunneedglobalip.minecraft.client;

import dev.sugawa.serverunneedglobalip.core.LogText;
import dev.sugawa.serverunneedglobalip.core.SugException;
import dev.sugawa.serverunneedglobalip.core.client.ListedServer;
import dev.sugawa.serverunneedglobalip.core.client.TargetServer;
import java.io.IOException;
import java.net.UnknownHostException;
import java.time.Duration;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * Pings as a normal server, and also as a server exposed over https only if that does not connect
 * in time.
 *
 * <p>No HTTP request is sent to a server that the normal ping reaches in time.
 */
public final class HttpModePing {
    /**
     * Time to wait for the normal connection. After that, HTTP is also tried while still waiting
     * for the normal connection.
     */
    static final Duration NORMAL_CONNECT_GRACE = Duration.ofSeconds(5);

    /** Logger. */
    private static final Logger LOGGER = LogManager.getLogger(HttpModePing.class);

    /** Whether the thread is running the vanilla status ping. */
    private static final ThreadLocal<Boolean> NORMAL = ThreadLocal.withInitial(() -> false);

    private HttpModePing() {}

    /** Returns whether this is inside the vanilla status ping. If so, it is not intercepted. */
    public static boolean isNormalPing() {
        return NORMAL.get();
    }

    /**
     * Leaves a normal server to vanilla, and shows the fetched information for a server exposed
     * over https. Blocks until one of them is done.
     *
     * <p>Throws the same exception as vanilla if it is neither kind of server.
     *
     * @param normalPing does the vanilla status ping. Inside it, {@link #isNormalPing} is true
     */
    public static void ping(TargetServer server, NormalPing normalPing, HttpModeDisplay display)
            throws UnknownHostException {
        CompletableFuture<Void> normal = startNormal(normalPing);
        if (connectsNormally(normal)) {
            HttpModeServers.forget(server);
            return;
        }
        Optional<ListedServer> listed = tryHttp(server);
        if (!listed.isPresent()) {
            HttpModeServers.forget(server);
            awaitNormal(normal);
            return;
        }
        HttpModeServers.remember(server);
        display.show(listed.get());
    }

    /** Starts the vanilla status ping on another thread. */
    private static CompletableFuture<Void> startNormal(NormalPing normalPing) {
        CompletableFuture<Void> result = new CompletableFuture<>();
        Thread thread =
                new Thread(
                        () -> {
                            NORMAL.set(true);
                            try {
                                normalPing.ping();
                                result.complete(null);
                            } catch (Throwable e) {
                                result.completeExceptionally(e);
                            }
                        },
                        "sug-normal-ping");
        thread.setDaemon(true);
        thread.start();
        return result;
    }

    /**
     * Returns whether vanilla connected within the wait time. Also true if it ended without an
     * exception because the host does not exist.
     */
    private static boolean connectsNormally(CompletableFuture<Void> normal) {
        try {
            normal.get(NORMAL_CONNECT_GRACE.toNanos(), TimeUnit.NANOSECONDS);
            return true;
        } catch (ExecutionException | TimeoutException e) {
            return false;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return true;
        }
    }

    /** Queries the server as one exposed over https. Empty if it is not one. */
    private static Optional<ListedServer> tryHttp(TargetServer server) {
        try {
            return Optional.of(SugClientHolder.get().list(server));
        } catch (SugException | IOException | RuntimeException e) {
            LOGGER.debug(
                    LogText.of(server)
                            + " did not respond as a ServerUnneedGlobalIP server: "
                            + LogText.of(e));
            return Optional.empty();
        }
    }

    /**
     * Waits for the vanilla result and throws the same exception. Other checked exceptions are
     * wrapped in a type that does not change what vanilla shows.
     */
    private static void awaitNormal(CompletableFuture<Void> normal) throws UnknownHostException {
        try {
            normal.join();
        } catch (CompletionException e) {
            Throwable cause = e.getCause();
            if (cause instanceof UnknownHostException) {
                throw (UnknownHostException) cause;
            }
            if (cause instanceof RuntimeException) {
                throw (RuntimeException) cause;
            }
            if (cause instanceof Error) {
                throw (Error) cause;
            }
            throw new IllegalStateException(cause);
        }
    }
}
