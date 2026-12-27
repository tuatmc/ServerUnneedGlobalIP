package dev.sugawa.serverunneedglobalip.forge.server;

import io.netty.buffer.Unpooled;
import net.minecraft.network.PacketBuffer;

/** Buffer that keeps the last text written to it, even if a packet could not carry it. */
final class TextCapture extends PacketBuffer {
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
    public PacketBuffer writeString(String text, int maxLength) {
        captured = text;
        return this;
    }
}
