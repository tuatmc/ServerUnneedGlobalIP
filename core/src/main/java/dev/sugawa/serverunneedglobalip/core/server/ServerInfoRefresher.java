package dev.sugawa.serverunneedglobalip.core.server;

import dev.sugawa.serverunneedglobalip.core.SugException;
import java.io.Closeable;
import java.io.IOException;
import java.time.Duration;
import java.util.concurrent.ScheduledThreadPoolExecutor;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

/** serverinfoを一定の間隔で更新する. 失敗しても次の回でやり直す. */
final class ServerInfoRefresher implements Closeable {
    /** 失敗したときにやり直すまでの時間. 標準の10時間を待つと, 12時間でキャッシュから消えるため短くする. */
    private static final Duration RETRY_DELAY = Duration.ofMinutes(10);

    /** STUNで止まることがあるので, パケットの再送のタイマーと分ける. */
    private final ScheduledThreadPoolExecutor timer = createTimer();

    /** 更新する間隔. */
    private final Duration interval;

    /** 更新する処理. */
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
        return new ScheduledThreadPoolExecutor(
                1,
                Thread.ofPlatform().name("sug-serverinfo-timer").daemon().factory(),
                new ThreadPoolExecutor.DiscardPolicy());
    }

    /** 最初の間隔を待ち始める. */
    void start() {
        timer.scheduleWithFixedDelay(
                this::refresh, interval.toNanos(), interval.toNanos(), TimeUnit.NANOSECONDS);
    }

    /** 次の更新をやめる. 実行中の更新は待たない. */
    @Override
    public void close() {
        timer.shutdown();
    }

    /** 更新し, 失敗すれば知らせる. */
    private void refresh() {
        try {
            publication.publish();
        } catch (SugException | IOException | RuntimeException e) {
            onFailure.accept(e);
        }
    }

    /** serverinfoを作って公開する処理. */
    @FunctionalInterface
    interface Publication {
        /** 終わるまでブロックする. */
        void publish() throws SugException, IOException;
    }
}
