package dev.sugawa.serverunneedglobalip.core.signaling;

import java.util.Optional;

/** 接続のIDで, 答える相手を選ぶ. */
@FunctionalInterface
public interface ConnectionIdFilter {
    /** このIDを送った相手に答えてよいか. 送らなければ空. 要求のたびに, 応答のスレッドで呼ぶ. */
    boolean accepts(Optional<String> connectionId);
}
