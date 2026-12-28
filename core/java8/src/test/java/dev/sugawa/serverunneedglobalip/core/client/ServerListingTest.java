package dev.sugawa.serverunneedglobalip.core.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import dev.sugawa.serverunneedglobalip.core.DaemonThreads;
import dev.sugawa.serverunneedglobalip.core.signaling.ServerAddresses;
import dev.sugawa.serverunneedglobalip.core.signaling.ServerInfo;
import dev.sugawa.serverunneedglobalip.core.signaling.SignalingException;
import java.io.InterruptedIOException;
import java.net.InetSocketAddress;
import java.time.Duration;
import java.util.Optional;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.FutureTask;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.Test;

class ServerListingTest {
    private static final InetSocketAddress GLOBAL = new InetSocketAddress("203.0.113.1", 1);
    private static final TargetServer SERVER = new TargetServer("a", Optional.empty());
    private static final TargetServer WITH_ID = new TargetServer("a", Optional.of("id"));
    private static final ServerInfo INFO =
            new ServerInfo(new ServerAddresses(GLOBAL, GLOBAL), Optional.empty());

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
        assertSame(infoFailure, failureOf(SERVER, failingFetch, failingCheck));
        now.addAndGet(ServerListing.REUSE.toNanos() - 1);
        assertSame(infoFailure, failureOf(SERVER, failingFetch, failingCheck));
        assertEquals(1, fetches.get());

        now.incrementAndGet();
        ListedServer listed = listing.list(SERVER, () -> INFO, failingCheck);
        assertListed(Optional.of(natFailure), listed);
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
                                () -> listing.list(SERVER, fetch, check)));
        FutureTask<ListedServer> remaining =
                new FutureTask<>(() -> listing.list(SERVER, fetch, check));
        Thread interruptedThread = DaemonThreads.start("test-interrupted", interrupted);
        DaemonThreads.start("test-remaining", remaining);
        interruptedThread.interrupt();
        interrupted.get();

        SignalingException failure = new SignalingException("test");
        assertSame(
                failure,
                failureOf(
                        WITH_ID,
                        () -> {
                            throw failure;
                        },
                        check));
        release.countDown();
        assertListed(Optional.empty(), remaining.get());
        assertEquals(1, fetches.get());
        assertEquals(1, checks.get());
    }

    @Test
    void checksNatOnlyAfterServerInfo() throws Exception {
        Callable<InetSocketAddress> check =
                () -> {
                    checks.incrementAndGet();
                    return GLOBAL;
                };
        assertThrows(
                SignalingException.class,
                () ->
                        listing.list(
                                SERVER,
                                () -> {
                                    throw new SignalingException("test");
                                },
                                check));
        assertEquals(0, checks.get());
        assertListed(Optional.empty(), listing.list(WITH_ID, () -> INFO, check));
        assertEquals(1, checks.get());
    }

    @Test
    void keepsTheAnswerTimeWhenReused() throws Exception {
        Callable<ServerInfo> fetch =
                () -> {
                    now.addAndGet(5);
                    return INFO;
                };
        Callable<InetSocketAddress> check =
                () -> {
                    now.addAndGet(100);
                    return GLOBAL;
                };
        for (int i = 0; i < 2; i++) {
            assertEquals(Duration.ofNanos(5), listing.list(SERVER, fetch, check).answerTime());
        }
    }

    private static void assertListed(Optional<Exception> natFailure, ListedServer listed) {
        assertSame(INFO, listed.info());
        assertEquals(natFailure, listed.natFailure());
    }

    private Exception failureOf(
            TargetServer server, Callable<ServerInfo> fetch, Callable<InetSocketAddress> check) {
        return assertThrows(SignalingException.class, () -> listing.list(server, fetch, check));
    }
}
