package dev.sugawa.serverunneedglobalip.core.stream;

/** 32bitで一周するseqnumと, 一周しない64bitの位置の変換. */
final class StreamPosition {
    private StreamPosition() {}

    /** seqnumが指す位置のうち, 基準に最も近いもの. */
    static long fromSeqnum(int seqnum, long reference) {
        return reference + (seqnum - (int) reference);
    }

    /** 位置をseqnumにする. */
    static int toSeqnum(long position) {
        return (int) position;
    }
}
