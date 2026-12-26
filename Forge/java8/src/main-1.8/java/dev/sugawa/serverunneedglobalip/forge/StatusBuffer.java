package dev.sugawa.serverunneedglobalip.forge;

import io.netty.buffer.Unpooled;
import net.minecraft.network.PacketBuffer;

/**
 * Buffer that only holds the JSON of a status packet, also if it is longer than the packet could
 * carry.
 */
public final class StatusBuffer extends PacketBuffer {
    /** JSON of the packet. */
    private String json;

    /** Creates a buffer that a packet can be written to. */
    public StatusBuffer() {
        this("");
    }

    /** Creates a buffer that a packet can be read from. */
    public StatusBuffer(String json) {
        super(Unpooled.EMPTY_BUFFER);
        this.json = json;
    }

    /** Returns the JSON of the packet. */
    public String json() {
        return json;
    }

    /** Keeps the text instead of writing it. */
    @Override
    public PacketBuffer writeString(String text) {
        json = text;
        return this;
    }

    /** Returns the text as it is. */
    @Override
    public String readStringFromBuffer(int maxLength) {
        return json;
    }
}
