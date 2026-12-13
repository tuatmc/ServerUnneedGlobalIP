package dev.sugawa.serverunneedglobalip.core.signaling.http;

import java.time.Duration;
import java.util.function.LongSupplier;

/** 接続要求の数を, 送信元を区別せずに制限する. トンネルを通るので, 送信元のIPは使えない. */
final class RequestRateLimit {
    /** 続けて受け付ける数. 接続の確立中の上限と同じ. */
    static final int STANDARD_BURST = 16;

    /** 1件分が回復するまでの時間. ntfy.shの制限と同じ. */
    static final Duration STANDARD_INTERVAL = Duration.ofSeconds(5);

    /** 貯められる数. */
    private final int burst;

    /** 1件分が回復するまでの時間. */
    private final long intervalNanos;

    /** 現在の時刻. */
    private final LongSupplier nanoClock;

    /** 今受け付けられる数. */
    private int available;

    /** 回復を数え始めた時刻. */
    private long refilledAt;

    RequestRateLimit(int burst, Duration interval, LongSupplier nanoClock) {
        this.burst = burst;
        this.intervalNanos = interval.toNanos();
        this.nanoClock = nanoClock;
        this.available = burst;
        this.refilledAt = nanoClock.getAsLong();
    }

    /** 標準の値で作る. */
    static RequestRateLimit standard() {
        return new RequestRateLimit(STANDARD_BURST, STANDARD_INTERVAL, System::nanoTime);
    }

    /** 1件を受け付けられれば数えてtrue. */
    synchronized boolean tryAcquire() {
        refill();
        if (available == 0) {
            return false;
        }
        available--;
        return true;
    }

    /** 次の1件を受け付けられるまでの秒数. 切り上げる. */
    synchronized long secondsUntilNext() {
        refill();
        long waitNanos = available > 0 ? 0 : refilledAt + intervalNanos - nanoClock.getAsLong();
        return Math.ceilDiv(waitNanos, Duration.ofSeconds(1).toNanos());
    }

    /** 経過した時間の分を回復する. */
    private void refill() {
        long now = nanoClock.getAsLong();
        long recovered = (now - refilledAt) / intervalNanos;
        if (recovered == 0) {
            return;
        }
        available = (int) Math.min(burst, available + recovered);
        refilledAt = available == burst ? now : refilledAt + recovered * intervalNanos;
    }
}
