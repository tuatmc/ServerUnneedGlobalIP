package dev.sugawa.serverunneedglobalip.core.config;

import java.time.Duration;

/**
 * サーバとクライアントの共通の設定.
 *
 * @param stun1 STUNサーバ1のアドレス
 * @param stun2 STUNサーバ2のアドレス
 * @param checkTimeout STUNチェックのタイムアウト時間
 * @param helloTimeout HELLOパケットのタイムアウト時間
 * @param helloCount HELLOパケットの送信回数
 * @param retransmitTimeout 再送タイムアウト
 * @param ackDelay ACKパケットを送るまでの待ち時間
 */
public record CommonConfig(
        String stun1,
        String stun2,
        Duration checkTimeout,
        Duration helloTimeout,
        int helloCount,
        Duration retransmitTimeout,
        Duration ackDelay) {}
