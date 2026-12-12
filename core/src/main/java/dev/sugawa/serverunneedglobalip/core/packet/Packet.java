package dev.sugawa.serverunneedglobalip.core.packet;

import java.nio.ByteBuffer;

/** sugパケット. */
public sealed interface Packet {

    /** 接続確立用のパケット. */
    record Hello() implements Packet {}

    /**
     * データを運ぶパケット.
     *
     * @param seqnum payload先頭のバイト位置
     * @param acknum 受信済みの次のバイト位置
     * @param probe Path MTUのプローブ (DATAANDPROBE)
     * @param gap 受信側に欠落がある
     * @param payload 1バイト以上のデータ
     */
    record Data(int seqnum, int acknum, boolean probe, boolean gap, ByteBuffer payload)
            implements Packet {}

    /**
     * 受信済み位置の通知.
     *
     * @param acknum 受信済みの次のバイト位置
     * @param gap 受信側に欠落がある
     */
    record Ack(int acknum, boolean gap) implements Packet {}

    /**
     * 送信終了の通知.
     *
     * @param seqnum 最後のDATAの次のバイト位置
     */
    record Fin(int seqnum) implements Packet {}
}
