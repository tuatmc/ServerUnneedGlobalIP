package dev.sugawa.serverunneedglobalip.core.stream;

import java.nio.ByteBuffer;

/** 1つのDATAかDATAANDPROBEで送る範囲. */
final class Segment {
    /** 先頭の位置. */
    private long start;

    /** 送るデータ. */
    private final ByteBuffer payload;

    /** DATAANDPROBEで送るか. */
    private final boolean probe;

    /** 最後に送った時刻. */
    private long sentAtNanos;

    /** 範囲を作る. */
    Segment(long start, ByteBuffer payload, boolean probe) {
        this.start = start;
        this.payload = payload;
        this.probe = probe;
    }

    /** 先頭の位置. */
    long start() {
        return start;
    }

    /** 末尾の次の位置. */
    long end() {
        return start + payload.remaining();
    }

    /** 位置を含むか. */
    boolean contains(long position) {
        return start <= position && position < end();
    }

    /** DATAANDPROBEで送るか. */
    boolean isProbe() {
        return probe;
    }

    /** 送るデータの複製. */
    ByteBuffer payload() {
        return payload.duplicate();
    }

    /** 最後に送った時刻. */
    long sentAtNanos() {
        return sentAtNanos;
    }

    /** 送った時刻を記録する. */
    void markSent(long nowNanos) {
        sentAtNanos = nowNanos;
    }

    /** 指定した位置より前を取り除く. */
    void trimBefore(long position) {
        payload.position(payload.position() + (int) (position - start));
        start = position;
    }
}
