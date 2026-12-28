package dev.sugawa.serverunneedglobalip.core.server;

import dev.sugawa.serverunneedglobalip.core.DaemonThreads;
import dev.sugawa.serverunneedglobalip.core.SugException;
import java.io.Closeable;
import java.io.IOException;
import java.time.Duration;
import java.util.concurrent.ScheduledThreadPoolExecutor;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

/** Refreshes the server info at a fixed interval. After a failure, tries again the next time. */
final class ServerInfoRefresher implements Closeable {
    /** Separate from the timer for packet retransmission, because STUN can block it. */
    private final ScheduledThreadPoolExecutor timer = createTimer();

    /** Refresh interval. */
    private final Duration interval;

    /** Refresh action. */
    private final Publication publication;

    /** Receives the failures. */
    private final Consumer<Exception> onFailure;

    ServerInfoRefresher(Duration interval, Publication publication, Consumer<Exception> onFailure) {
        this.interval = interval;
        this.publication = publication;
        this.onFailure = onFailure;
    }

    /** Creates a timer that discards tasks scheduled after it is stopped. */
    private static ScheduledThreadPoolExecutor createTimer() {
        return new ScheduledThreadPoolExecutor(
                1,
                DaemonThreads.factory("sug-serverinfo-timer"),
                new ThreadPoolExecutor.DiscardPolicy());
    }

    /** Starts waiting for the first interval. */
    void start() {
        timer.scheduleWithFixedDelay(
                this::refresh, interval.toNanos(), interval.toNanos(), TimeUnit.NANOSECONDS);
    }

    /** Cancels further refreshes. Does not wait for a running refresh. */
    @Override
    public void close() {
        timer.shutdown();
    }

    /** Refreshes the server info and reports a failure. */
    private void refresh() {
        try {
            publication.publish();
        } catch (SugException | IOException | RuntimeException e) {
            onFailure.accept(e);
        }
    }

    /** Action that creates and publishes the server info. */
    @FunctionalInterface
    interface Publication {
        /** Blocks until it is done. */
        void publish() throws SugException, IOException;
    }
}
