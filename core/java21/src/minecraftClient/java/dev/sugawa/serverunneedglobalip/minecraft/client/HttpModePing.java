package dev.sugawa.serverunneedglobalip.minecraft.client;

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
import net.minecraft.client.multiplayer.ServerData;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Pings as a normal server, and also as a server exposed over https only if that does not connect
 * in time.
 *
 * <p>No HTTP request is sent to a server that the normal ping reaches in time.
 */
final class HttpModePing {
    /**
     * Time to wait for the normal connection. After that, HTTP is also tried while still waiting
     * for the normal connection.
     */
    static final Duration NORMAL_CONNECT_GRACE = Duration.ofSeconds(5);

    /** Logger. */
    private static final Logger LOGGER = LoggerFactory.getLogger(HttpModePing.class);

    /** Whether the thread is running the vanilla status ping. */
    private static final ThreadLocal<Boolean> NORMAL = ThreadLocal.withInitial(() -> false);

    private HttpModePing() {}

    /** Returns whether this is inside the vanilla status ping. If so, it is not intercepted. */
    static boolean isNormalPing() {
        return NORMAL.get();
    }

    /**
     * Leaves a normal server to vanilla, and shows the fetched information for a server exposed
     * over https.
     */
    static void ping(
            ServerData data, TargetServer server, Runnable onPongResponse, NormalPing normalPing)
            throws UnknownHostException {
        CompletableFuture<Void> normal = startNormal(normalPing);
        if (connectsNormally(normal)) {
            HttpModeServers.forgetHost(server.host());
            return;
        }
        Optional<ListedServer> listed = tryHttp(server);
        if (listed.isEmpty()) {
            HttpModeServers.forget(server);
            awaitNormal(normal);
            return;
        }
        HttpModeServers.remember(server);
        SugServerPing.show(data, server.host(), listed.get(), normalPing);
        onPongResponse.run();
    }

    /** Starts the vanilla status ping on another thread. */
    private static CompletableFuture<Void> startNormal(NormalPing normalPing) {
        CompletableFuture<Void> result = new CompletableFuture<>();
        Thread.ofPlatform()
                .name("sug-normal-ping")
                .daemon()
                .start(() -> {
                    NORMAL.set(true);
                    try {
                        normalPing.ping();
                        result.complete(null);
                    } catch (Throwable e) {
                        result.completeExceptionally(e);
                    }
                });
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
                    "{} did not respond as a ServerUnneedGlobalIP server: {}",
                    server,
                    e.toString());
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
            switch (e.getCause()) {
                case UnknownHostException cause -> throw cause;
                case RuntimeException cause -> throw cause;
                case Error cause -> throw cause;
                default -> throw new IllegalStateException(e.getCause());
            }
        }
    }
}
