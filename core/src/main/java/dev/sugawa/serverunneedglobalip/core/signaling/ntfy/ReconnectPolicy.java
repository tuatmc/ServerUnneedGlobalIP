package dev.sugawa.serverunneedglobalip.core.signaling.ntfy;

import java.time.Duration;

/**
 * 購読をつなぎ直す条件.
 *
 * @param idleTimeout 何も届かないとき切断とみなすまでの時間
 * @param minDelay つなぎ直すまでの最初の待ち時間
 * @param maxDelay 失敗が続いたときの待ち時間の上限
 */
record ReconnectPolicy(Duration idleTimeout, Duration minDelay, Duration maxDelay) {
    /** 標準の値. Ntfyのkeepaliveは45秒ごとに届く. */
    static final ReconnectPolicy DEFAULT =
            new ReconnectPolicy(
                    Duration.ofSeconds(120), Duration.ofSeconds(1), Duration.ofSeconds(30));

    /** 次の待ち時間. 購読が長く続いていれば最初の値に戻す. */
    Duration nextDelay(Duration previous, Duration connected) {
        if (connected.compareTo(maxDelay) >= 0) {
            return minDelay;
        }
        Duration doubled = previous.multipliedBy(2);
        return doubled.compareTo(maxDelay) < 0 ? doubled : maxDelay;
    }
}
