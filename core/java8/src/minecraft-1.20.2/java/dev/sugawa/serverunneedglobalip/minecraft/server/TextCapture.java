package dev.sugawa.serverunneedglobalip.minecraft.server;

import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;

/** Buffer that keeps the last text written to it, even if a packet could not carry it. */
final class TextCapture extends FriendlyByteBuf {
    /** Last text written. */
    private String captured = "";

    TextCapture() {
        super(Unpooled.EMPTY_BUFFER);
    }

    /** Returns the last text written. */
    String captured() {
        return captured;
    }

    /** Keeps the text instead of writing it. The method without a limit calls this one. */
    @Override
    public FriendlyByteBuf writeUtf(String text, int maxLength) {
        captured = text;
        return this;
    }
}
