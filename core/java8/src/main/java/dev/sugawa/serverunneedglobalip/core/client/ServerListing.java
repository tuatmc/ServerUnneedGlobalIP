package dev.sugawa.serverunneedglobalip.core.client;

import dev.sugawa.serverunneedglobalip.core.SugException;
import dev.sugawa.serverunneedglobalip.core.signaling.ServerInfo;
import java.io.IOException;
import java.io.InterruptedIOException;
import java.net.InetSocketAddress;
import java.time.Duration;
import java.util.Optional;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Future;
import java.util.function.LongSupplier;

/**
 * Runs the NAT check only after the server info is fetched. Both continue to the end even if the
 * calling thread is interrupted.
 */
final class ServerListing {
    /**
     * Time to reuse results. Refreshing the list repeatedly does not add requests to the server or
     * STUN.
     */
    static final Duration REUSE = Duration.ofSeconds(10);

    /** Single key, because all servers share the result of the NAT check. */
    private static final String NAT_KEY = "nat";

    /** Server info of each server. */
    private final RecentResults<TargetServer, ServerInfo> infos;

    /** Result of the NAT check. */
    private final RecentResults<String, InetSocketAddress> natChecks;

    ServerListing(LongSupplier nanoClock) {
        infos = new RecentResults<>("sug-list-serverinfo", REUSE, nanoClock);
        natChecks = new RecentResults<>("sug-list-nat", REUSE, nanoClock);
    }

    /**
     * Waits for both to end. Does not query STUN for a host that may not be a server with this mod.
     */
    ListedServer list(
            TargetServer server,
            Callable<ServerInfo> fetchInfo,
            Callable<InetSocketAddress> checkNat)
            throws SugException, IOException {
        try {
            ServerInfo info = resultOf(infos.get(server, fetchInfo));
            return new ListedServer(info, failureOf(natChecks.get(NAT_KEY, checkNat)));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            InterruptedIOException interrupted =
                    new InterruptedIOException("Getting the server's information was interrupted");
            interrupted.initCause(e);
            throw interrupted;
        }
    }

    /** Waits for the result. If it failed, throws that exception. */
    private static ServerInfo resultOf(Future<ServerInfo> info)
            throws SugException, IOException, InterruptedException {
        try {
            return info.get();
        } catch (ExecutionException e) {
            throwIfExpected(e.getCause());
            throw new IllegalStateException(e.getCause());
        }
    }

    /** Throws the cause as it is, unless it is of a type that fetching does not throw. */
    private static void throwIfExpected(Throwable cause) throws SugException, IOException {
        if (cause instanceof SugException) {
            throw (SugException) cause;
        }
        if (cause instanceof IOException) {
            throw (IOException) cause;
        }
        if (cause instanceof RuntimeException) {
            throw (RuntimeException) cause;
        }
    }

    /** Waits for the end and returns the reason if it failed. */
    private static Optional<Exception> failureOf(Future<?> check) throws InterruptedException {
        try {
            check.get();
            return Optional.empty();
        } catch (ExecutionException e) {
            Throwable cause = e.getCause();
            return Optional.of(cause instanceof Exception ? (Exception) cause : e);
        }
    }
}
