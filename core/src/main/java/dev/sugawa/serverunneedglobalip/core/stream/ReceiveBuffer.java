package dev.sugawa.serverunneedglobalip.core.stream;

import java.nio.ByteBuffer;
import java.util.ArrayDeque;
import java.util.Map;
import java.util.Optional;
import java.util.Queue;
import java.util.TreeMap;

/** 受信側. DATAを並べ替え, 重複を除いて連続したデータにする. */
final class ReceiveBuffer {
    /** 保持するバイト数の上限. */
    private static final int MAX_BYTES = ReliableStream.MAX_BUFFERED_BYTES;

    /** 保持するDATAの個数の上限. 小さいDATAの管理領域でメモリを使い切らせない. */
    private static final int MAX_PIECES = 64 * 1024;

    /** 欠落の先にあるDATA. 先頭の位置の順. */
    private final TreeMap<Long, ByteBuffer> held = new TreeMap<>();

    /** 連続して受信でき, 取り出されるのを待つデータ. */
    private final Queue<ByteBuffer> ready = new ArrayDeque<>();

    /** {@link #held}のバイト数. */
    private int heldBytes;

    /** {@link #ready}のバイト数. */
    private int readyBytes;

    /** 次に受信したい位置. */
    private long next;

    /** FINを受信したか. */
    private boolean finReceived;

    /** FINが指す位置. */
    private long finPosition;

    /** 連続したデータを捨てるか. */
    private boolean discarding;

    /** 最初の位置を指定して作る. */
    ReceiveBuffer(long start) {
        next = start;
    }

    /**
     * DATAを受け取る.
     *
     * @return ACKを返す必要があるか. 上限やFINを超えて捨てたときはfalse
     */
    boolean accept(int seqnum, ByteBuffer payload) {
        long start = StreamPosition.fromSeqnum(seqnum, next);
        long end = start + payload.remaining();
        if (finReceived && end > finPosition) {
            return false;
        }
        if (end <= next) {
            return true;
        }
        if (isReadyFull() || end - next > MAX_BYTES) {
            return false;
        }
        if (start > next) {
            return hold(start, payload);
        }
        deliver(start, payload);
        deliverHeld();
        return true;
    }

    /** 取り出し待ちが上限に達したか. */
    private boolean isReadyFull() {
        return !discarding && (readyBytes >= MAX_BYTES || ready.size() >= MAX_PIECES);
    }

    /** 欠落の先のDATAを保持する. 上限を超えるならfalse. */
    private boolean hold(long start, ByteBuffer payload) {
        Map.Entry<Long, ByteBuffer> previous = held.floorEntry(start);
        if (previous != null && endOf(previous) >= start + payload.remaining()) {
            return true;
        }
        if (held.size() >= MAX_PIECES || heldBytes + payload.remaining() > MAX_BYTES) {
            return false;
        }
        ByteBuffer replaced = held.put(start, payload);
        heldBytes += payload.remaining() - (replaced == null ? 0 : replaced.remaining());
        return true;
    }

    /** DATAの末尾の次の位置. */
    private static long endOf(Map.Entry<Long, ByteBuffer> data) {
        return data.getKey() + data.getValue().remaining();
    }

    /** 欠落が埋まった分を取り出し待ちに移す. */
    private void deliverHeld() {
        while (!held.isEmpty() && held.firstKey() <= next) {
            Map.Entry<Long, ByteBuffer> first = held.pollFirstEntry();
            heldBytes -= first.getValue().remaining();
            deliver(first.getKey(), first.getValue());
        }
    }

    /** 受信済みの部分を除いて取り出し待ちに加える. */
    private void deliver(long start, ByteBuffer payload) {
        int received = (int) (next - start);
        if (received >= payload.remaining()) {
            return;
        }
        ByteBuffer fresh = received == 0 ? payload : copyFrom(payload, received);
        next += fresh.remaining();
        if (!discarding) {
            readyBytes += fresh.remaining();
            ready.add(fresh);
        }
    }

    /** 先頭を除いた複製. 元の大きな配列を保持し続けないようにコピーする. */
    private static ByteBuffer copyFrom(ByteBuffer payload, int offset) {
        ByteBuffer rest = payload.position(payload.position() + offset);
        return ByteBuffer.allocate(rest.remaining()).put(rest).flip();
    }

    /** 連続したデータを1つ取り出す. */
    Optional<ByteBuffer> poll() {
        Optional<ByteBuffer> data = Optional.ofNullable(ready.poll());
        data.ifPresent(buffer -> readyBytes -= buffer.remaining());
        return data;
    }

    /** 以後に連続したデータを捨てる. 受信した位置は進める. */
    void discardIncoming() {
        discarding = true;
    }

    /**
     * FINを受け取る.
     *
     * @return 2回目以降や, 受信済みの位置より前を指すものはfalse
     */
    boolean acceptFin(int seqnum) {
        long position = StreamPosition.fromSeqnum(seqnum, next);
        if (finReceived || position < next) {
            return false;
        }
        finReceived = true;
        finPosition = position;
        return true;
    }

    /** FINを受信したか. */
    boolean isFinReceived() {
        return finReceived;
    }

    /** FINの位置まで連続して受信できたか. */
    boolean isComplete() {
        return finReceived && next >= finPosition;
    }

    /** 欠落があるか. */
    boolean hasGap() {
        return !held.isEmpty() || missingBytes() > 0;
    }

    /** FINの位置までに足りないバイト数. */
    int missingBytes() {
        return finReceived ? (int) Math.max(0, finPosition - next) : 0;
    }

    /** 次に受信したいseqnum. */
    int acknum() {
        return StreamPosition.toSeqnum(next);
    }
}
