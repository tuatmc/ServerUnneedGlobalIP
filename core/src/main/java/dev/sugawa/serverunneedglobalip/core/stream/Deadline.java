package dev.sugawa.serverunneedglobalip.core.stream;

import java.util.OptionalLong;
import java.util.stream.Stream;

/** 解除できる期限. 時刻は差分で比較する. */
final class Deadline {
    /** 期限があるか. */
    private boolean armed;

    /** 期限の時刻. */
    private long atNanos;

    /** 期限を設定する. */
    void arm(long atNanos) {
        this.atNanos = atNanos;
        armed = true;
    }

    /** 期限を無くす. */
    void disarm() {
        armed = false;
    }

    /** 期限があるか. */
    boolean isArmed() {
        return armed;
    }

    /** 期限を過ぎたか. */
    boolean isReached(long nowNanos) {
        return armed && nowNanos - atNanos >= 0;
    }

    /** 期限の時刻. 無ければ空. */
    OptionalLong at() {
        return armed ? OptionalLong.of(atNanos) : OptionalLong.empty();
    }

    /** 最も早い時刻. */
    static OptionalLong earliest(OptionalLong... candidates) {
        return Stream.of(candidates)
                .flatMapToLong(OptionalLong::stream)
                .reduce((a, b) -> a - b <= 0 ? a : b);
    }
}
