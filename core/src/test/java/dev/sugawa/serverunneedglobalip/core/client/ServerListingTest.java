package dev.sugawa.serverunneedglobalip.core.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import dev.sugawa.serverunneedglobalip.core.signaling.GameVersion;
import dev.sugawa.serverunneedglobalip.core.signaling.ServerInfo;
import dev.sugawa.serverunneedglobalip.core.signaling.SignalingException;
import java.io.InterruptedIOException;
import java.net.InetSocketAddress;
import java.util.Optional;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.FutureTask;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.Test;

class ServerListingTest {
    private static final InetSocketAddress GLOBAL = new InetSocketAddress("203.0.113.1", 1);
    private static final ServerInfo INFO =
            new ServerInfo(GLOBAL, GLOBAL, "", new GameVersion("", 0));

    private final AtomicLong now = new AtomicLong();
    private final ServerListing listing = new ServerListing(now::get);
    private final AtomicInteger fetches = new AtomicInteger();
    private final AtomicInteger checks = new AtomicInteger();

    @Test
    void reusesFailuresForTenSecondsAfterCompletion() throws Exception {
        SignalingException infoFailure = new SignalingException("test");
        IllegalStateException natFailure = new IllegalStateException("test");
        Callable<ServerInfo> failingFetch =
                () -> {
                    fetches.incrementAndGet();
                    now.addAndGet(ServerListing.REUSE.toNanos());
                    throw infoFailure;
                };
        Callable<InetSocketAddress> failingCheck =
                () -> {
                    throw natFailure;
                };
        assertSame(infoFailure, failureOf("a", failingFetch, failingCheck));
        now.addAndGet(ServerListing.REUSE.toNanos() - 1);
        assertSame(infoFailure, failureOf("a", failingFetch, failingCheck));
        assertEquals(1, fetches.get());

        now.incrementAndGet();
        ListedServer listed = listing.list("a", () -> INFO, failingCheck);
        assertEquals(new ListedServer(INFO, Optional.of(natFailure)), listed);
    }

    @Test
    void interruptingOneCallerKeepsSharedLookups() throws Exception {
        CountDownLatch release = new CountDownLatch(1);
        Callable<ServerInfo> fetch =
                () -> {
                    fetches.incrementAndGet();
                    release.await();
                    return INFO;
                };
        Callable<InetSocketAddress> check =
                () -> {
                    checks.incrementAndGet();
                    release.await();
                    return GLOBAL;
                };
        FutureTask<Exception> interrupted =
                new FutureTask<>(() ->
                        assertThrows(
                                InterruptedIOException.class,
                                () -> listing.list("a", fetch, check)));
        FutureTask<ListedServer> remaining =
                new FutureTask<>(() -> listing.list("a", fetch, check));
        Thread interruptedThread = Thread.ofPlatform().daemon().start(interrupted);
        Thread.ofPlatform().daemon().start(remaining);
        interruptedThread.interrupt();
        interrupted.get();

        SignalingException failure = new SignalingException("test");
        assertSame(
                failure,
                failureOf(
                        "b",
                        () -> {
                            throw failure;
                        },
                        check));
        release.countDown();
        assertEquals(new ListedServer(INFO, Optional.empty()), remaining.get());
        assertEquals(1, fetches.get());
        assertEquals(1, checks.get());
    }

    @Test
    void checksNatOnlyAfterServerInfoForHttpMode() throws Exception {
        Callable<InetSocketAddress> check =
                () -> {
                    checks.incrementAndGet();
                    return GLOBAL;
                };
        assertThrows(
                SignalingException.class,
                () ->
                        listing.listAfterInfo(
                                "a",
                                () -> {
                                    throw new SignalingException("test");
                                },
                                check));
        assertEquals(0, checks.get());
        assertEquals(
                new ListedServer(INFO, Optional.empty()),
                listing.listAfterInfo("b", () -> INFO, check));
        assertEquals(1, checks.get());
    }

    private Exception failureOf(
            String topic, Callable<ServerInfo> fetch, Callable<InetSocketAddress> check) {
        return assertThrows(SignalingException.class, () -> listing.list(topic, fetch, check));
    }
}
