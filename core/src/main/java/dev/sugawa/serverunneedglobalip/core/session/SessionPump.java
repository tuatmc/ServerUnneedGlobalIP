package dev.sugawa.serverunneedglobalip.core.session;

import dev.sugawa.serverunneedglobalip.core.packet.Packet;
import dev.sugawa.serverunneedglobalip.core.packet.PacketCodec;
import dev.sugawa.serverunneedglobalip.core.udp.UdpEndpoint;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.concurrent.Future;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** 期限の処理とパケットの送信を, すべてタイマーのスレッドで行う. 受信スレッドは送信で止まらない. */
final class SessionPump {
    /** ロガー. */
    private static final Logger LOGGER = LoggerFactory.getLogger(SessionPump.class);

    /** 続けて送る個数. 残りは他のセッションの後に回す. */
    private static final int BATCH_SIZE = 64;

    /** 全セッションで共用するタイマー. */
    private final ScheduledExecutorService timer;

    /** 送信に使うソケット. */
    private final UdpEndpoint endpoint;

    /** 送信先. */
    private final InetSocketAddress peer;

    /** 送るものを持つストリーム. */
    private final SessionStream stream;

    /** 中継が無いまま切断が済んだときに呼ぶ. */
    private final Runnable onAbandoned;

    /** 実行を予約済みか. */
    private final AtomicBoolean requested = new AtomicBoolean();

    /** 次の期限の予約. タイマーのスレッドだけが触る. */
    private Future<?> nextDeadline;

    SessionPump(
            ScheduledExecutorService timer,
            UdpEndpoint endpoint,
            InetSocketAddress peer,
            SessionStream stream,
            Runnable onAbandoned) {
        this.timer = timer;
        this.endpoint = endpoint;
        this.peer = peer;
        this.stream = stream;
        this.onAbandoned = onAbandoned;
    }

    /** ストリームが変わったので, できるだけ早く処理する. */
    void request() {
        if (requested.compareAndSet(false, true)) {
            timer.execute(this::run);
        }
    }

    /** 期限の処理と送信を行い, 次の実行を予約する. */
    private void run() {
        requested.set(false);
        stream.advance();
        if (sendBatch()) {
            request();
            return;
        }
        scheduleNextDeadline();
        if (stream.isAbandoned()) {
            onAbandoned.run();
        }
    }

    /** 決まった個数まで送る. まだ残っているかもしれなければtrue. */
    private boolean sendBatch() {
        for (int i = 0; i < BATCH_SIZE; i++) {
            Optional<Packet> packet = stream.pollPacket();
            if (packet.isEmpty()) {
                return false;
            }
            send(packet.get());
        }
        return true;
    }

    /** 送信する. 失敗はロスと同じに扱う. */
    private void send(Packet packet) {
        try {
            endpoint.send(PacketCodec.encode(packet), peer);
        } catch (IOException e) {
            LOGGER.debug("Failed to send a UDP packet to {}", peer, e);
        }
    }

    /** 予約を次の期限に置き換える. */
    private void scheduleNextDeadline() {
        if (nextDeadline != null) {
            nextDeadline.cancel(false);
        }
        OptionalLong deadline = stream.nextDeadlineNanos();
        nextDeadline =
                deadline.isEmpty()
                        ? null
                        : timer.schedule(
                                this::run,
                                deadline.getAsLong() - System.nanoTime(),
                                TimeUnit.NANOSECONDS);
    }
}
