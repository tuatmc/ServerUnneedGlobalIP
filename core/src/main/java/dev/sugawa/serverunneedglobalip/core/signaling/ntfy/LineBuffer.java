package dev.sugawa.serverunneedglobalip.core.signaling.ntfy;

import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.Optional;
import java.util.Queue;

/** 届いたバイト列を行に分ける. 長すぎる行は捨てる. */
final class LineBuffer {
    /** 1行の上限. 4096バイトの本文がすべて6文字にエスケープされても収まる. */
    private static final int MAX_LINE_BYTES = 64 * 1024;

    /** 取り出し待ちの行. */
    private final Queue<String> lines = new ArrayDeque<>();

    /** 途中まで届いた行. */
    private final ByteArrayOutputStream partial = new ByteArrayOutputStream();

    /** 途中の行が上限を超えたか. */
    private boolean oversized;

    /** 届いたバイト列を足す. */
    void append(ByteBuffer bytes) {
        while (bytes.hasRemaining()) {
            byte next = bytes.get();
            if (next == '\n') {
                endLine();
            } else if (partial.size() < MAX_LINE_BYTES) {
                partial.write(next);
            } else {
                oversized = true;
            }
        }
    }

    /** 届き終えた行を取り出す. */
    Optional<String> poll() {
        return Optional.ofNullable(lines.poll());
    }

    /** 途中の行を確定する. */
    private void endLine() {
        if (!oversized) {
            lines.add(partial.toString(StandardCharsets.UTF_8));
        }
        partial.reset();
        oversized = false;
    }
}
