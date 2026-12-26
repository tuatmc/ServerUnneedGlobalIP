package dev.sugawa.serverunneedglobalip.core.signaling;

/** Thrown when the server's limit on connect requests is reached. */
public class SignalingLimitException extends SignalingException {
    private static final long serialVersionUID = 1L;

    public SignalingLimitException(String message) {
        super(message);
    }
}
