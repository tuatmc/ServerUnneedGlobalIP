package dev.sugawa.serverunneedglobalip.core.srvus;

import java.time.Duration;

/**
 * つなぎ直すまでの待ち時間.
 *
 * @param minDelay 最初の待ち時間
 * @param maxDelay 失敗が続いたときの上限. これ以上つながっていれば, 最初の待ち時間に戻す
 */
record ReconnectPolicy(Duration minDelay, Duration maxDelay) {
    /** 標準の値. */
    static final ReconnectPolicy DEFAULT =
            new ReconnectPolicy(Duration.ofSeconds(1), Duration.ofSeconds(30));

    /** 次の待ち時間. previousは前の待ち時間で, 最初は0. connectedはつながっていた時間. */
    Duration nextDelay(Duration previous, Duration connected) {
        if (previous.isZero() || connected.compareTo(maxDelay) >= 0) {
            return minDelay;
        }
        Duration doubled = previous.multipliedBy(2);
        return doubled.compareTo(maxDelay) < 0 ? doubled : maxDelay;
    }
}
