package dev.sugawa.serverunneedglobalip.core.signaling.http;

import dev.sugawa.serverunneedglobalip.core.DaemonThreads;
import java.io.Closeable;
import java.time.Duration;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.ScheduledThreadPoolExecutor;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

/**
 * Threads that answer HTTP requests. Limits the time one request may use a thread, and interrupts
 * the thread when the limit passes.
 *
 * <p>The JDK listener reads requests from a blocking {@code SocketChannel}, so an interrupt closes
 * only that connection. These threads never touch the UDP channel. The connection is also closed
 * when the queue exceeds its limit.
 */
final class HandlerThreads implements Executor, Closeable {
    /** Request being processed. */
    private static final ThreadLocal<Task> CURRENT = new ThreadLocal<>();

    /** Threads that process requests. */
    private final ThreadPoolExecutor pool;

    /** Timer that interrupts requests that ran out of time. */
    private final ScheduledThreadPoolExecutor timer =
            new ScheduledThreadPoolExecutor(1, DaemonThreads.factory("sug-http-timer"));

    /** Time one request may use a thread. */
    private final Duration limit;

    HandlerThreads(int threads, int queued, Duration limit) {
        this.pool =
                new ThreadPoolExecutor(
                        threads,
                        threads,
                        0,
                        TimeUnit.NANOSECONDS,
                        new ArrayBlockingQueue<>(queued),
                        DaemonThreads.numberedFactory("sug-http-"),
                        (exchange, rejecting) -> runInterrupted(exchange));
        this.limit = limit;
        timer.setRemoveOnCancelPolicy(true);
    }

    /**
     * Sets the remaining time of the request being processed on the calling thread to {@code time}
     * from now. Does nothing outside request processing.
     */
    static void extendCurrent(Duration time) {
        Task task = CURRENT.get();
        if (task != null) {
            task.schedule(time);
        }
    }

    /**
     * Processes the exchange within the time limit. If the queue is full or this is closed, the
     * connection is closed instead.
     */
    @Override
    public void execute(Runnable exchange) {
        pool.execute(() -> runWithinLimit(exchange));
    }

    /**
     * Runs the exchange on the calling thread with the interrupt status set, so that its first read
     * closes the connection. The JDK of Java 8 does not close it after an exception from {@link
     * #execute}.
     */
    private static void runInterrupted(Runnable exchange) {
        Thread.currentThread().interrupt();
        exchange.run();
    }

    /** Stops accepting new requests. Does not wait for requests being processed. */
    @Override
    public void close() {
        pool.shutdown();
        timer.shutdownNow();
    }

    /**
     * Runs the exchange, interrupts it when the limit passes, and clears the interrupt status when
     * it ends.
     */
    private void runWithinLimit(Runnable exchange) {
        Task task = new Task(Thread.currentThread());
        CURRENT.set(task);
        task.schedule(limit);
        try {
            exchange.run();
        } finally {
            task.finish();
            CURRENT.remove();
            Thread.interrupted();
        }
    }

    /** Time limit of one request. */
    private final class Task {
        /** Thread processing the request. */
        private final Thread thread;

        /** Scheduled interrupt. */
        private ScheduledFuture<?> deadline;

        /** Whether the request has ended. It is not interrupted after it ends. */
        private boolean finished;

        Task(Thread thread) {
            this.thread = thread;
        }

        /** Reschedules the interrupt to {@code time} from now. */
        synchronized void schedule(Duration time) {
            if (deadline != null) {
                deadline.cancel(false);
            }
            if (finished) {
                return;
            }
            try {
                deadline = timer.schedule(this::interrupt, time.toNanos(), TimeUnit.NANOSECONDS);
            } catch (RejectedExecutionException e) {
                thread.interrupt();
            }
        }

        /** Records the end of processing and cancels the scheduled interrupt. */
        synchronized void finish() {
            finished = true;
            if (deadline != null) {
                deadline.cancel(false);
            }
        }

        /** Interrupts the thread if the request has not ended. */
        private synchronized void interrupt() {
            if (!finished) {
                thread.interrupt();
            }
        }
    }
}
