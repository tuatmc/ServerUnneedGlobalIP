package dev.sugawa.serverunneedglobalip.core.signaling.http;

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
 * HTTPの要求に答えるスレッド. 1件がスレッドを使う時間に上限を置き, 過ぎたらinterruptする.
 *
 * <p>JDKの待ち受けは要求をブロッキングの{@code SocketChannel}で読むので, interruptするとその接続だけが閉じる. これらのスレッドはUDPのチャネルに触れない.
 * 待ち行列も上限を超えれば, JDKが接続を閉じる.
 */
final class HandlerThreads implements Executor, Closeable {
    /** 実行中の要求. */
    private static final ThreadLocal<Task> CURRENT = new ThreadLocal<>();

    /** 要求を処理するスレッド. */
    private final ThreadPoolExecutor pool;

    /** 時間切れの要求をinterruptするタイマー. */
    private final ScheduledThreadPoolExecutor timer =
            new ScheduledThreadPoolExecutor(
                    1, Thread.ofPlatform().name("sug-http-timer").daemon().factory());

    /** 1件の要求がスレッドを使える時間. */
    private final Duration limit;

    HandlerThreads(int threads, int queued, Duration limit) {
        this.pool =
                new ThreadPoolExecutor(
                        threads,
                        threads,
                        0,
                        TimeUnit.NANOSECONDS,
                        new ArrayBlockingQueue<>(queued),
                        Thread.ofPlatform().name("sug-http-", 0).daemon().factory());
        this.limit = limit;
        timer.setRemoveOnCancelPolicy(true);
    }

    /** 呼んだスレッドで処理中の要求の残り時間を, 今からtimeにする. 要求の処理の外では何もしない. */
    static void extendCurrent(Duration time) {
        Task task = CURRENT.get();
        if (task != null) {
            task.schedule(time);
        }
    }

    /** 時間を制限して処理する. 待ち行列が一杯なら例外を投げ, JDKが接続を閉じる. */
    @Override
    public void execute(Runnable exchange) {
        pool.execute(() -> runWithinLimit(exchange));
    }

    /** 新しい要求を受け付けない. 処理中の要求は待たない. */
    @Override
    public void close() {
        pool.shutdown();
        timer.shutdownNow();
    }

    /** 上限を過ぎたらinterruptし, 終わったらinterruptの状態を戻す. */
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

    /** 1件の要求の時間切れ. */
    private final class Task {
        /** 処理しているスレッド. */
        private final Thread thread;

        /** 予約したinterrupt. */
        private ScheduledFuture<?> deadline;

        /** 終わったか. 終わった後はinterruptしない. */
        private boolean finished;

        Task(Thread thread) {
            this.thread = thread;
        }

        /** 今からtimeの後にinterruptするよう予約し直す. */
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

        /** 処理の終わりを記録し, 予約を取り消す. */
        synchronized void finish() {
            finished = true;
            if (deadline != null) {
                deadline.cancel(false);
            }
        }

        /** 終わっていなければinterruptする. */
        private synchronized void interrupt() {
            if (!finished) {
                thread.interrupt();
            }
        }
    }
}
