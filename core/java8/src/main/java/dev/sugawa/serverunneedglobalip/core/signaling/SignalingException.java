package dev.sugawa.serverunneedglobalip.core.signaling;

import dev.sugawa.serverunneedglobalip.core.SugException;

/** Thrown when signaling fails. */
public class SignalingException extends SugException {
    private static final long serialVersionUID = 1L;

    public SignalingException(String message) {
        super(message);
    }

    public SignalingException(String message, Throwable cause) {
        super(message, cause);
    }
}
