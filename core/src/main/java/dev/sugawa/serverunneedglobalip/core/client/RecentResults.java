package dev.sugawa.serverunneedglobalip.core.client;

import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.Future;
import java.util.concurrent.FutureTask;
import java.util.function.LongSupplier;

/** 同じキーの処理を同時に1つだけ動かし, 終わってから一定時間は, 失敗も含めて結果を使い回す. */
final class RecentResults<K, V> {
    /** 処理を動かすスレッドの名前. */
    private final String threadName;

    /** 終わった結果を使い回す時間. */
    private final long reuseNanos;

    /** 現在の時刻. */
    private final LongSupplier nanoClock;

    /** 実行中か, 使い回せる処理. */
    private final Map<K, Lookup<V>> lookups = new HashMap<>();

    RecentResults(String threadName, Duration reuse, LongSupplier nanoClock) {
        this.threadName = threadName;
        this.reuseNanos = reuse.toNanos();
        this.nanoClock = nanoClock;
    }

    /** 使い回せる結果が無ければ, 別のスレッドで処理を始める. 他の呼び出しと共有するので, 結果をcancelしない. */
    synchronized Future<V> get(K key, Callable<V> action) {
        lookups.values().removeIf(this::isExpired);
        Lookup<V> recent = lookups.get(key);
        if (recent != null) {
            return recent.result;
        }
        Lookup<V> started = new Lookup<>(action, nanoClock);
        Thread.ofPlatform().name(threadName).daemon().start(started.result);
        lookups.put(key, started);
        return started.result;
    }

    /** 終わってから使い回す時間を過ぎたか. */
    private boolean isExpired(Lookup<V> lookup) {
        Long finishedAt = lookup.finishedAtNanos;
        return finishedAt != null && nanoClock.getAsLong() - finishedAt >= reuseNanos;
    }

    /** 1回の処理. */
    private static final class Lookup<V> {
        /** 処理の結果. */
        private final FutureTask<V> result;

        /** 終わった時刻. 実行中ならnull. */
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
