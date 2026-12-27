package dev.sugawa.serverunneedglobalip.minecraft.client;

import dev.sugawa.serverunneedglobalip.core.LogText;
import io.netty.buffer.Unpooled;
import java.io.IOException;
import java.net.UnknownHostException;
import java.util.Optional;
import net.minecraft.network.Connection;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.status.ClientboundStatusResponsePacket;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * Makes vanilla process a status received over HTTP as the response to its status ping. The display
 * becomes the same as for a normal connection.
 */
public final class StatusReplay {
    /** Logger. */
    private static final Logger LOGGER = LogManager.getLogger(StatusReplay.class);

    /**
     * Limit for writing the status. Reading checks the real limit, in characters, but Minecraft
     * before 1.19 counts the bytes when it writes.
     */
    private static final int MAX_BYTES = 32767 * 4;

    /** Response to give to the status ping of the thread. Absent when not replaying. */
    private static final ThreadLocal<ClientboundStatusResponsePacket> RESPONSE =
            new ThreadLocal<>();

    private StatusReplay() {}

    /**
     * Makes the vanilla status ping process the status and returns true. If the status cannot be
     * read, does nothing and returns false.
     */
    static boolean replay(String host, String status, NormalPing normalPing)
            throws UnknownHostException {
        Optional<ClientboundStatusResponsePacket> response = decode(host, status);
        if (!response.isPresent()) {
            return false;
        }
        RESPONSE.set(response.get());
        try {
            normalPing.ping();
        } finally {
            RESPONSE.remove();
        }
        return true;
    }

    /** Returns whether this thread is replaying. */
    public static boolean isReplaying() {
        return RESPONSE.get() != null;
    }

    /** Returns a connection that responds without connecting to the server, if replaying. */
    public static Optional<Connection> connection() {
        return Optional.ofNullable(RESPONSE.get()).map(ReplayConnection::new);
    }

    /**
     * Reads the status in the same way as a normal response. Depending on how the peer built it,
     * even an Error can occur. The content from the peer is not logged.
     */
    private static Optional<ClientboundStatusResponsePacket> decode(String host, String status) {
        try {
            FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
            buffer.writeUtf(status, MAX_BYTES);
            ClientboundStatusResponsePacket response = new ClientboundStatusResponsePacket();
            response.read(buffer);
            return Optional.of(response);
        } catch (IOException | RuntimeException | StackOverflowError | OutOfMemoryError e) {
            LOGGER.warn(
                    "Could not read the status of "
                            + LogText.of(host)
                            + ": "
                            + e.getClass().getName());
            return Optional.empty();
        }
    }
}
