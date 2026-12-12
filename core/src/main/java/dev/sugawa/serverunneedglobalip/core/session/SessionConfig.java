package dev.sugawa.serverunneedglobalip.core.session;

import java.time.Duration;

/**
 * セッションの設定.
 *
 * @param helloTimeout 接続の確立を待つ全体の制限時間
 * @param helloCount 制限時間の中でHELLOを送る回数
 * @param retransmitTimeout 再送タイムアウト
 * @param ackDelay DATAを受信してからACKを送るまでの待ち時間
 */
public record SessionConfig(
        Duration helloTimeout, int helloCount, Duration retransmitTimeout, Duration ackDelay) {}
