package dev.sugawa.serverunneedglobalip.core.stream;

import java.nio.ByteBuffer;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.LinkedHashSet;
import java.util.Optional;
import java.util.OptionalLong;

/** 送信側. データをDATAの大きさに分け, ACKされるまで保持して再送する. */
final class SendBuffer {
    /** payloadの大きさ. */
    private final PathMtuProber prober;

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

    /** 早い再送をした最後の位置. */
    private long lastFastRetransmit;

    /** 最初の位置を指定して作る. */
    SendBuffer(StreamConfig config, long start) {
        prober = new PathMtuProber(config.maxPayloadSize());
        retransmitNanos = config.retransmitTimeout().toNanos();
        acked = start;
        next = start;
        lastFastRetransmit = start - 1;
    }

    /** データを分割して送信待ちにする. */
    void write(ByteBuffer data, long nowNanos) {
        while (data.hasRemaining()) {
            if (prober.canProbe(data.remaining())) {
                writeProbe(take(data, prober.probeSize()), nowNanos);
            } else {
                send(append(data), nowNanos);
            }
        }
    }

    /** DATAANDPROBEを送信待ちにする. ACK待ちには, 落ちたときに再送する大きさに分けて加える. */
    private void writeProbe(ByteBuffer payload, long nowNanos) {
        Segment probe = new Segment(next, payload.duplicate(), true);
        while (payload.hasRemaining()) {
            startTimeout(append(payload), nowNanos);
        }
        outgoing.add(probe);
        prober.sent(probe);
    }

    /** データの先頭から1つのDATAの分を取り, ACK待ちに加える. */
    private Segment append(ByteBuffer data) {
        int size = Math.min(data.remaining(), prober.confirmedSize());
        Segment segment = new Segment(next, take(data, size), false);
        next += size;
        unacked.add(segment);
        return segment;
    }

    /** データの先頭から指定したバイト数を取る. */
    private static ByteBuffer take(ByteBuffer data, int size) {
        ByteBuffer taken = data.slice(data.position(), size);
        data.position(data.position() + size);
        return taken;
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
        prober.acknowledge(position);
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

    /** 欠落した先頭の範囲を, 同じ位置につき1回だけ待たずに再送する. プローブなら中身をすべて再送する. */
    private void fastRetransmit(long nowNanos) {
        if (unacked.isEmpty() || acked <= lastFastRetransmit) {
            return;
        }
        long end = prober.loseAt(acked).orElse(unacked.peek()).end();
        for (Segment segment : unacked) {
            if (segment.start() >= end) {
                return;
            }
            send(segment, nowNanos);
            lastFastRetransmit = segment.start();
        }
    }

    /** 再送タイムアウトを過ぎた範囲を再送する. あれば, 先頭の範囲を期限によらず最初に送る. */
    void retransmitExpired(long nowNanos) {
        if (!hasExpired(nowNanos)) {
            return;
        }
        retransmit(unacked.getFirst(), nowNanos);
        while (hasExpired(nowNanos)) {
            retransmit(bySentTime.getFirst(), nowNanos);
        }
    }

    /** 再送タイムアウトを過ぎた範囲があるか. */
    private boolean hasExpired(long nowNanos) {
        return !bySentTime.isEmpty()
                && nowNanos - bySentTime.getFirst().sentAtNanos() >= retransmitNanos;
    }

    /** 再送する. プローブの中ならプローブを終える. */
    private void retransmit(Segment segment, long nowNanos) {
        prober.loseAt(segment.start());
        send(segment, nowNanos);
    }

    /** 送信待ちにして, 再送の起点を更新する. */
    private void send(Segment segment, long nowNanos) {
        startTimeout(segment, nowNanos);
        outgoing.add(segment);
    }

    /** 再送の起点を更新する. */
    private void startTimeout(Segment segment, long nowNanos) {
        segment.markSent(nowNanos);
        bySentTime.remove(segment);
        bySentTime.add(segment);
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
