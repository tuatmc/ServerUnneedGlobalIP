package dev.sugawa.serverunneedglobalip.core.stream;

import java.time.Duration;

/**
 * ストリームの設定.
 *
 * @param retransmitTimeout 再送タイムアウト
 * @param ackDelay DATAを受信してからACKを送るまでの待ち時間
 * @param maxPayloadSize DATAのpayloadの最大バイト数. 1200以下ならPath MTUをプローブしない
 */
public record StreamConfig(Duration retransmitTimeout, Duration ackDelay, int maxPayloadSize) {

    /** 再送やデータの分割が終わらなくなる値を拒否する. */
    public StreamConfig {
        if (!retransmitTimeout.isPositive() || ackDelay.isNegative() || maxPayloadSize < 1) {
            throw new IllegalArgumentException("retransmitTimeout, ackDelay or maxPayloadSize");
        }
    }
}
