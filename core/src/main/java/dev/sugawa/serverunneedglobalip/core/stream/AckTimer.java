package dev.sugawa.serverunneedglobalip.core.stream;

import java.util.OptionalLong;

/** ACKパケットを送る時期を決める. */
final class AckTimer {
    /** ACKを送るまでの待ち時間. */
    private final long delayNanos;

    /** ACKを送る期限. */
    private final Deadline deadline = new Deadline();

    /** ACKをすぐ送るか. */
    private boolean due;

    /** 待ち時間を指定して作る. */
    AckTimer(long delayNanos) {
        this.delayNanos = delayNanos;
    }

    /** 待ち時間の後にACKを送る. 既に待っていれば延ばさない. */
    void schedule(long nowNanos) {
        if (!due && !deadline.isArmed()) {
            deadline.arm(nowNanos + delayNanos);
        }
    }

    /** 待たずにACKを送る. */
    void sendNow() {
        deadline.disarm();
        due = true;
    }

    /** 期限を過ぎていればACKを送る. */
    void advance(long nowNanos) {
        if (deadline.isReached(nowNanos)) {
            sendNow();
        }
    }

    /** acknumを送ったので取り消す. */
    void acknumSent() {
        deadline.disarm();
        due = false;
    }

    /** ACKをすぐ送るか. */
    boolean isDue() {
        return due;
    }

    /** ACKを送る期限. */
    OptionalLong at() {
        return deadline.at();
    }
}
