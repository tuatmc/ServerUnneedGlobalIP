package dev.sugawa.serverunneedglobalip.core.server;

import dev.sugawa.serverunneedglobalip.core.SugException;
import java.io.Closeable;
import java.io.IOException;
import java.time.Duration;
import java.util.concurrent.ScheduledThreadPoolExecutor;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

/** Ntfyのキャッシュから消える前にserverinfoを送り直す. */
final class ServerInfoRefresher implements Closeable {
    /** 失敗したときにやり直すまでの時間. 標準の10時間を待つと, 12時間でキャッシュから消えるため短くする. */
    private static final Duration RETRY_DELAY = Duration.ofMinutes(10);

    /** STUNで止まることがあるので, 再送のタイマーと分ける. */
    private final ScheduledThreadPoolExecutor timer = createTimer();

    /** 送り直す間隔. */
    private final Duration interval;

    /** 送り直す処理. */
    private final Publication publication;

    /** 失敗の通知先. */
    private final Consumer<Exception> onFailure;

    ServerInfoRefresher(Duration interval, Publication publication, Consumer<Exception> onFailure) {
        this.interval = interval;
        this.publication = publication;
        this.onFailure = onFailure;
    }

    /** 止めた後の予約を捨てるタイマーを作る. */
    private static ScheduledThreadPoolExecutor createTimer() {
        ScheduledThreadPoolExecutor timer =
                new ScheduledThreadPoolExecutor(
                        1,
                        Thread.ofPlatform().name("sug-serverinfo-timer").daemon().factory(),
                        new ThreadPoolExecutor.DiscardPolicy());
        timer.setExecuteExistingDelayedTasksAfterShutdownPolicy(false);
        return timer;
    }

    /** 最初の間隔を待ち始める. */
    void start() {
        schedule(interval);
    }

    /** 次の送り直しをやめる. 実行中の送り直しは待たない. */
    @Override
    public void close() {
        timer.shutdown();
    }

    /** 送り直し, 次を予約する. */
    private void refresh() {
        try {
            publication.publish();
            schedule(interval);
        } catch (SugException | IOException | RuntimeException e) {
            schedule(interval.compareTo(RETRY_DELAY) < 0 ? interval : RETRY_DELAY);
            onFailure.accept(e);
        }
    }

    /** 指定した時間の後に送り直す. */
    private void schedule(Duration delay) {
        timer.schedule(this::refresh, delay.toNanos(), TimeUnit.NANOSECONDS);
    }

    /** serverinfoを作って送る処理. */
    @FunctionalInterface
    interface Publication {
        /** 終わるまでブロックする. */
        void publish() throws SugException, IOException;
    }
}
