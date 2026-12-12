package dev.sugawa.serverunneedglobalip.core.stream;

import dev.sugawa.serverunneedglobalip.core.packet.Packet;
import java.nio.ByteBuffer;
import java.util.Optional;
import java.util.OptionalLong;

/**
 * 再送付きの双方向ストリーム. スレッドもタイマーもロックも持たない.
 *
 * <p>時刻には{@link System#nanoTime()}と同じ性質の値を渡す. 操作のたびに{@link #pollPacket()}, {@link #pollData()},
 * {@link #nextDeadlineNanos()}を見る.
 */
public final class ReliableStream {
    /** 未ACKと受信データをそれぞれ保持する上限のバイト数. */
    public static final int MAX_BUFFERED_BYTES = 8 * 1024 * 1024;

    /** 送信側. */
    private final SendBuffer sender;

    /** 受信側. */
    private final ReceiveBuffer receiver;

    /** ACKの時期. */
    private final AckTimer ackTimer;

    /** ACKが進まないことの検出. */
    private final StallDetector stallDetector = new StallDetector();

    /** 切断の進み具合. */
    private final CloseState closeState;

    /**
     * ストリームを作る.
     *
     * @param config 設定
     */
    public ReliableStream(StreamConfig config) {
        this(config, 0);
    }

    /** 両方向の最初のseqnumを指定して作る. */
    ReliableStream(StreamConfig config, int firstSeqnum) {
        long start = Integer.toUnsignedLong(firstSeqnum);
        sender = new SendBuffer(config, start);
        receiver = new ReceiveBuffer(start);
        ackTimer = new AckTimer(config.ackDelay().toNanos());
        closeState = new CloseState(config.retransmitTimeout().toNanos());
    }

    /**
     * データを送る. {@link #finish}の後は無視する.
     *
     * @param data 送るデータ. 以後書き換えてはいけない
     * @param nowNanos 現在時刻
     */
    public void write(ByteBuffer data, long nowNanos) {
        if (closeState.isFinishing() || finished()) {
            return;
        }
        sender.write(data, nowNanos);
        stallDetector.update(sender.unackedBytes(), false, nowNanos);
    }

    /**
     * 相手からのパケットを処理する. 不正な位置を指すものは無視する.
     *
     * @param packet 受信したパケット
     * @param nowNanos 現在時刻
     */
    public void receive(Packet packet, long nowNanos) {
        if (finished()) {
            return;
        }
        switch (packet) {
            case Packet.Hello hello -> {}
            case Packet.Data data -> {
                receiveAcknum(data.acknum(), data.gap(), nowNanos);
                receiveData(data, nowNanos);
            }
            case Packet.Ack ack -> receiveAcknum(ack.acknum(), ack.gap(), nowNanos);
            case Packet.Fin fin -> receiveFin(fin, nowNanos);
        }
        completeIfClosed();
    }

    /** 相手のacknumを反映する. */
    private void receiveAcknum(int acknum, boolean gap, long nowNanos) {
        boolean progressed = sender.acknowledge(acknum, gap, nowNanos);
        if (!closeState.isFinishing()) {
            stallDetector.update(sender.unackedBytes(), progressed, nowNanos);
        }
    }

    /** DATAを受け取り, ACKを予定する. */
    private void receiveData(Packet.Data data, long nowNanos) {
        if (receiver.accept(data.seqnum(), data.payload())) {
            scheduleAck(nowNanos);
        }
    }

    /** FINを受け取り, 欠落が埋まるのを待つ上限を決める. */
    private void receiveFin(Packet.Fin fin, long nowNanos) {
        if (receiver.acceptFin(fin.seqnum())) {
            closeState.startLimit(nowNanos);
            scheduleAck(nowNanos);
        }
    }

    /** ACKを予定する. 相手のデータがすべて揃ったら待たない. */
    private void scheduleAck(long nowNanos) {
        if (receiver.isComplete()) {
            ackTimer.sendNow();
        } else {
            ackTimer.schedule(nowNanos);
        }
    }

    /** 上限を待たずに破棄してよいかを判定する. */
    private void completeIfClosed() {
        boolean nothingToSend = sender.unackedBytes() == 0 || receiver.isFinReceived();
        if (receiver.isComplete() || closeState.isFinishing() && nothingToSend) {
            closeState.complete();
        }
    }

    /**
     * 期限を過ぎた再送, ACK, 打ち切りを行う.
     *
     * @param nowNanos 現在時刻
     */
    public void advance(long nowNanos) {
        if (finished()) {
            return;
        }
        if (closeState.isLimitReached(nowNanos)) {
            closeState.expire(receiver.missingBytes());
        } else if (stallDetector.isStalled(nowNanos)) {
            sender.cancelOutgoing();
            closeState.stall();
        } else {
            sender.retransmitExpired(nowNanos);
            ackTimer.advance(nowNanos);
        }
    }

    /**
     * 送信を終え, 残りのDATAの後にFINを送る. 以後に届いたDATAは捨てる. 2回目以降は無視する.
     *
     * @param nowNanos 現在時刻
     */
    public void finish(long nowNanos) {
        if (closeState.isFinishing() || finished()) {
            return;
        }
        closeState.startFinishing(nowNanos);
        stallDetector.stop();
        receiver.discardIncoming();
        completeIfClosed();
    }

    /**
     * 送るパケットを1つ取り出す. {@link #finished()}の後も残りを返す.
     *
     * @return 送るパケット. 無ければ空
     */
    public Optional<Packet> pollPacket() {
        Optional<Segment> segment = sender.poll();
        if (segment.isPresent()) {
            ackTimer.acknumSent();
            return segment.map(this::toData);
        }
        if (ackTimer.isDue()) {
            ackTimer.acknumSent();
            return Optional.of(new Packet.Ack(receiver.acknum(), receiver.hasGap()));
        }
        return closeState.pollFin()
                ? Optional.of(new Packet.Fin(sender.endSeqnum()))
                : Optional.empty();
    }

    /** 最新のacknumを載せたDATAにする. */
    private Packet toData(Segment segment) {
        return new Packet.Data(
                StreamPosition.toSeqnum(segment.start()),
                receiver.acknum(),
                segment.isProbe(),
                receiver.hasGap(),
                segment.payload());
    }

    /**
     * 連続して受信できたデータを1つ取り出す. {@link #finished()}の後も残りを返す.
     *
     * @return 受信したデータ. 無ければ空
     */
    public Optional<ByteBuffer> pollData() {
        return receiver.poll();
    }

    /**
     * 次に{@link #advance}を呼ぶ時刻.
     *
     * @return 時刻. 予定が無ければ空
     */
    public OptionalLong nextDeadlineNanos() {
        return finished()
                ? OptionalLong.empty()
                : Deadline.earliest(
                        sender.retransmitAt(),
                        ackTimer.at(),
                        stallDetector.at(),
                        closeState.limitAt());
    }

    /**
     * ACKされていないバイト数.
     *
     * @return {@link #MAX_BUFFERED_BYTES}以上の間は{@link #write}を控える
     */
    public int unackedBytes() {
        return sender.unackedBytes();
    }

    /**
     * 破棄してよいか.
     *
     * @return 切断が済んだか, 打ち切ったらtrue
     */
    public boolean finished() {
        return closeState.isFinished();
    }

    /**
     * 相手のFINから上限までに届かなかったバイト数.
     *
     * @return 普段は0
     */
    public int missingBytes() {
        return closeState.missingBytes();
    }

    /**
     * 未ACKが上限に達したままACKが進まず打ち切ったか.
     *
     * @return 打ち切ったら{@link #finished()}とともにtrue
     */
    public boolean stalled() {
        return closeState.isStalled();
    }
}
