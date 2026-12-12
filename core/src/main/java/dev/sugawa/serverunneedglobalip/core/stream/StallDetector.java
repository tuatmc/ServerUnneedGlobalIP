package dev.sugawa.serverunneedglobalip.core.stream;

import java.time.Duration;
import java.util.OptionalLong;

/** 未ACKが上限に達したままacknumが進まないことを検出する. */
final class StallDetector {
    /** 打ち切るまでの時間. Minecraftのタイムアウトと同じ. */
    private static final long LIMIT_NANOS = Duration.ofSeconds(30).toNanos();

    /** 打ち切る期限. */
    private final Deadline deadline = new Deadline();

    /** 未ACKの変化を反映する. */
    void update(int unackedBytes, boolean progressed, long nowNanos) {
        if (unackedBytes < ReliableStream.MAX_BUFFERED_BYTES) {
            deadline.disarm();
        } else if (progressed || !deadline.isArmed()) {
            deadline.arm(nowNanos + LIMIT_NANOS);
        }
    }

    /** 検出をやめる. */
    void stop() {
        deadline.disarm();
    }

    /** 打ち切る時刻を過ぎたか. */
    boolean isStalled(long nowNanos) {
        return deadline.isReached(nowNanos);
    }

    /** 打ち切る時刻. */
    OptionalLong at() {
        return deadline.at();
    }
}
