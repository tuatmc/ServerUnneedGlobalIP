package dev.sugawa.serverunneedglobalip.core.stream;

import java.util.OptionalLong;

/** 切断の進み具合. */
final class CloseState {
    /** 上限を再送タイムアウトの何倍にするか. */
    private static final int LIMIT_FACTOR = 5;

    /** 自分か相手のFINから破棄するまでの上限. */
    private final long limitNanos;

    /** 破棄する期限. */
    private final Deadline limit = new Deadline();

    /** 自分が送信を終えたか. */
    private boolean finishing;

    /** FINが送信待ちか. */
    private boolean finPending;

    /** 破棄してよいか. */
    private boolean finished;

    /** ACKが進まず打ち切ったか. */
    private boolean stalled;

    /** 上限までに届かなかったバイト数. */
    private int missingBytes;

    /** 再送タイムアウトを指定して作る. */
    CloseState(long retransmitNanos) {
        limitNanos = retransmitNanos * LIMIT_FACTOR;
    }

    /** 自分の送信を終え, FINを送信待ちにする. */
    void startFinishing(long nowNanos) {
        finishing = true;
        finPending = true;
        startLimit(nowNanos);
    }

    /** 上限の起点を決める. */
    void startLimit(long nowNanos) {
        limit.arm(nowNanos + limitNanos);
    }

    /** 上限を過ぎたか. */
    boolean isLimitReached(long nowNanos) {
        return limit.isReached(nowNanos);
    }

    /** 上限の時刻. */
    OptionalLong limitAt() {
        return limit.at();
    }

    /** 破棄してよいとする. */
    void complete() {
        finished = true;
    }

    /** 上限を過ぎたので打ち切る. */
    void expire(int missingBytes) {
        this.missingBytes = missingBytes;
        finished = true;
    }

    /** ACKが進まないので, FINを送信待ちにして打ち切る. */
    void stall() {
        stalled = true;
        finPending = true;
        finished = true;
    }

    /** FINが送信待ちなら取り出す. */
    boolean pollFin() {
        boolean pending = finPending;
        finPending = false;
        return pending;
    }

    /** 自分が送信を終えたか. */
    boolean isFinishing() {
        return finishing;
    }

    /** 破棄してよいか. */
    boolean isFinished() {
        return finished;
    }

    /** ACKが進まず打ち切ったか. */
    boolean isStalled() {
        return stalled;
    }

    /** 上限までに届かなかったバイト数. */
    int missingBytes() {
        return missingBytes;
    }
}
