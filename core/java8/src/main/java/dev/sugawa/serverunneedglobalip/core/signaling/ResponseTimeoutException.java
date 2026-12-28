package dev.sugawa.serverunneedglobalip.core.signaling;

/** Thrown when no response arrives from the server within the time limit. */
public class ResponseTimeoutException extends SignalingException {
    private static final long serialVersionUID = 1L;

    public ResponseTimeoutException(String message) {
        super(message);
    }
}
