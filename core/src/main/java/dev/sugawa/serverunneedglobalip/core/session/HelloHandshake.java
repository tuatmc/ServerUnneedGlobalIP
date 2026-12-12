package dev.sugawa.serverunneedglobalip.core.session;

import dev.sugawa.serverunneedglobalip.core.packet.Packet;
import java.time.Duration;
import java.util.OptionalLong;

/** HELLOの送信時期と確立の判定. スレッドもタイマーもロックも持たない. */
final class HelloHandshake {
    /** 送信間隔の下限. 回数の設定が極端に大きくても送り続けないようにする. */
    private static final long MIN_INTERVAL_NANOS = Duration.ofMillis(50).toNanos();

    /** 自分の役割. */
    private final Role role;

    /** 送信間隔. */
    private final long intervalNanos;

    /** 確立を諦める時刻. */
    private final long expiresAtNanos;

    /** 次に送る時刻. */
    private long nextSendAtNanos;

    /** 確立までに送る残りの回数. */
    private int remainingCount;

    /** 届いたHELLOに返す残りの回数. サーバ同士や自分自身とつながったときに, 返し合いを終わらせる. */
    private long remainingReplies;

    /** HELLOが送信待ちか. */
    private boolean helloPending;

    /** 進み具合. */
    private State state = State.WAITING;

    /** 最初のHELLOは{@link #advance}ですぐ送る. */
    HelloHandshake(Role role, Duration timeout, int count, long nowNanos) {
        this.role = role;
        intervalNanos = Math.max(timeout.toNanos() / count, MIN_INTERVAL_NANOS);
        expiresAtNanos = nowNanos + timeout.toNanos();
        nextSendAtNanos = nowNanos;
        remainingCount = count;
        remainingReplies = maxHellosFromClient(count);
    }

    /** クライアントが送る最大の回数. 確立までの回数と, 確立したときの1回. */
    private static long maxHellosFromClient(int count) {
        return count + 1L;
    }

    /** 相手からのパケットを処理する. 確立前はどの種類でもHELLOとみなす. */
    void receive(Packet packet) {
        if (state == State.EXPIRED) {
            return;
        }
        boolean justEstablished = isWaiting();
        state = State.ESTABLISHED;
        helloPending |= role == Role.SERVER ? acceptsReplyTo(packet) : justEstablished;
    }

    /** サーバが返すべきHELLOか. 返せる回数を1つ減らす. */
    private boolean acceptsReplyTo(Packet packet) {
        return packet instanceof Packet.Hello && remainingReplies-- > 0;
    }

    /** 時刻が来たHELLOを送信待ちにし, 制限時間を過ぎたら諦める. */
    void advance(long nowNanos) {
        if (!isWaiting()) {
            return;
        }
        if (nowNanos - expiresAtNanos >= 0) {
            state = State.EXPIRED;
            helloPending = false;
        } else if (remainingCount > 0 && nowNanos - nextSendAtNanos >= 0) {
            helloPending = true;
            remainingCount--;
            nextSendAtNanos = nowNanos + intervalNanos;
        }
    }

    /** HELLOが送信待ちなら取り出す. */
    boolean pollHello() {
        boolean pending = helloPending;
        helloPending = false;
        return pending;
    }

    /** 次に{@link #advance}を呼ぶ時刻. 確立を待っていなければ空. */
    OptionalLong nextDeadlineNanos() {
        if (!isWaiting()) {
            return OptionalLong.empty();
        }
        boolean sendsAgain = remainingCount > 0 && nextSendAtNanos - expiresAtNanos < 0;
        return OptionalLong.of(sendsAgain ? nextSendAtNanos : expiresAtNanos);
    }

    /** 確立を待っているか. */
    boolean isWaiting() {
        return state == State.WAITING;
    }

    /** 相手と確立したか. */
    boolean isEstablished() {
        return state == State.ESTABLISHED;
    }

    /** 制限時間を過ぎたか. */
    boolean isExpired() {
        return state == State.EXPIRED;
    }

    /** 進み具合. */
    private enum State {
        /** 相手からのパケットを待っている. */
        WAITING,
        /** 確立した. */
        ESTABLISHED,
        /** 諦めた. */
        EXPIRED
    }
}
