package dev.sugawa.serverunneedglobalip.core.stream;

import java.nio.ByteBuffer;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.LinkedHashSet;
import java.util.Optional;
import java.util.OptionalLong;

/** 送信側. データをDATAの大きさに分け, ACKされるまで保持して再送する. */
final class SendBuffer {
    /** 経路によらず届くとみなすpayloadの大きさ. */
    private static final int INITIAL_PAYLOAD_SIZE = 1200;

    /** payloadの最大バイト数. */
    private final int maxPayloadSize;

    /** 再送タイムアウト. */
    private final long retransmitNanos;

    /** ACK待ちの範囲. 位置の順. */
    private final Deque<Segment> unacked = new ArrayDeque<>();

    /** ACK待ちの範囲. 送った時刻の順. */
    private final LinkedHashSet<Segment> bySentTime = new LinkedHashSet<>();

    /** 取り出されるのを待つ範囲. */
    private final LinkedHashSet<Segment> outgoing = new LinkedHashSet<>();

    /** ACKされた位置. */
    private long acked;

    /** 次に書き込む位置. */
    private long next;

    /** 最後に早い再送をした位置. */
    private OptionalLong lastFastRetransmit = OptionalLong.empty();

    /** 最初の位置を指定して作る. */
    SendBuffer(StreamConfig config, long start) {
        maxPayloadSize = config.maxPayloadSize();
        retransmitNanos = config.retransmitTimeout().toNanos();
        acked = start;
        next = start;
    }

    /** データを分割して送信待ちにする. */
    void write(ByteBuffer data, long nowNanos) {
        while (data.hasRemaining()) {
            int size = Math.min(data.remaining(), payloadSize());
            Segment segment = new Segment(next, data.slice(data.position(), size));
            data.position(data.position() + size);
            next += size;
            unacked.add(segment);
            send(segment, nowNanos);
        }
    }

    /** 次のDATAに載せる最大バイト数. */
    private int payloadSize() {
        return Math.min(INITIAL_PAYLOAD_SIZE, maxPayloadSize);
    }

    /**
     * 相手のacknumを反映する. 送っていない位置や古い位置は無視する.
     *
     * @return ACKされた位置が進んだか
     */
    boolean acknowledge(int acknum, boolean gap, long nowNanos) {
        long position = StreamPosition.fromSeqnum(acknum, acked);
        if (position < acked || position > next) {
            return false;
        }
        boolean progressed = position > acked;
        releaseBefore(position);
        if (gap) {
            fastRetransmit(nowNanos);
        }
        return progressed;
    }

    /** 指定した位置より前を手放す. */
    private void releaseBefore(long position) {
        acked = position;
        while (!unacked.isEmpty() && unacked.peek().end() <= position) {
            Segment released = unacked.remove();
            bySentTime.remove(released);
            outgoing.remove(released);
        }
        if (!unacked.isEmpty() && unacked.peek().start() < position) {
            unacked.peek().trimBefore(position);
        }
    }

    /** 欠落した先頭の範囲を, 同じ位置につき1回だけ待たずに再送する. */
    private void fastRetransmit(long nowNanos) {
        OptionalLong position = OptionalLong.of(acked);
        if (unacked.isEmpty() || lastFastRetransmit.equals(position)) {
            return;
        }
        lastFastRetransmit = position;
        send(unacked.peek(), nowNanos);
    }

    /** 再送タイムアウトを過ぎた範囲を再送する. */
    void retransmitExpired(long nowNanos) {
        while (!bySentTime.isEmpty()
                && nowNanos - bySentTime.getFirst().sentAtNanos() >= retransmitNanos) {
            send(bySentTime.getFirst(), nowNanos);
        }
    }

    /** 送信待ちにして, 再送の起点を更新する. */
    private void send(Segment segment, long nowNanos) {
        segment.markSent(nowNanos);
        bySentTime.remove(segment);
        bySentTime.add(segment);
        outgoing.add(segment);
    }

    /** 送信待ちの範囲を1つ取り出す. */
    Optional<Segment> poll() {
        return outgoing.isEmpty() ? Optional.empty() : Optional.of(outgoing.removeFirst());
    }

    /** 送信待ちを取り消す. */
    void cancelOutgoing() {
        outgoing.clear();
    }

    /** 次に再送する時刻. */
    OptionalLong retransmitAt() {
        return bySentTime.isEmpty()
                ? OptionalLong.empty()
                : OptionalLong.of(bySentTime.getFirst().sentAtNanos() + retransmitNanos);
    }

    /** ACK待ちのバイト数. */
    int unackedBytes() {
        return (int) (next - acked);
    }

    /** 書き込んだデータの次のseqnum. */
    int endSeqnum() {
        return StreamPosition.toSeqnum(next);
    }
}
