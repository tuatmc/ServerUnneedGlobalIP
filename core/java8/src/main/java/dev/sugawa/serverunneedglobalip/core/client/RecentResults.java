package dev.sugawa.serverunneedglobalip.core.client;

import dev.sugawa.serverunneedglobalip.core.DaemonThreads;
import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.Future;
import java.util.concurrent.FutureTask;
import java.util.function.LongSupplier;

/**
 * Runs only one action per key at a time, and reuses its result, including a failure, for a fixed
 * time after it ends.
 */
final class RecentResults<K, V> {
    /** Name of the threads that run the actions. */
    private final String threadName;

    /** Time to reuse a finished result. */
    private final long reuseNanos;

    /** Source of the current time. */
    private final LongSupplier nanoClock;

    /** Actions that are running or whose results can be reused. */
    private final Map<K, Lookup<V>> lookups = new HashMap<>();

    RecentResults(String threadName, Duration reuse, LongSupplier nanoClock) {
        this.threadName = threadName;
        this.reuseNanos = reuse.toNanos();
        this.nanoClock = nanoClock;
    }

    /**
     * Starts the action in another thread if there is no reusable result. Do not cancel the result,
     * because other callers share it.
     */
    synchronized Future<V> get(K key, Callable<V> action) {
        lookups.values().removeIf(this::isExpired);
        Lookup<V> recent = lookups.get(key);
        if (recent != null) {
            return recent.result;
        }
        Lookup<V> started = new Lookup<>(action, nanoClock);
        DaemonThreads.start(threadName, started.result);
        lookups.put(key, started);
        return started.result;
    }

    /** Returns whether the reuse time has passed since the action ended. */
    private boolean isExpired(Lookup<V> lookup) {
        Long finishedAt = lookup.finishedAtNanos;
        return finishedAt != null && nanoClock.getAsLong() - finishedAt >= reuseNanos;
    }

    /** One run of an action. */
    private static final class Lookup<V> {
        /** Result of the action. */
        private final FutureTask<V> result;

        /** Time when the action ended. Null while it is running. */
        private volatile Long finishedAtNanos;

        Lookup(Callable<V> action, LongSupplier nanoClock) {
            result =
                    new FutureTask<>(() -> {
                        try {
                            return action.call();
                        } finally {
                            finishedAtNanos = nanoClock.getAsLong();
                        }
                    });
        }
    }
}
