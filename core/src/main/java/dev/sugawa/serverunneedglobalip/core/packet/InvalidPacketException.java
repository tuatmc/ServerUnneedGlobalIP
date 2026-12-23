package dev.sugawa.serverunneedglobalip.core.packet;

import dev.sugawa.serverunneedglobalip.core.SugException;

/** Thrown when a received packet does not follow the specification. */
public class InvalidPacketException extends SugException {
    private static final long serialVersionUID = 1L;

    /**
     * Creates the exception with the given reason.
     *
     * @param message reason for the rejection
     */
    public InvalidPacketException(String message) {
        super(message);
    }
}
