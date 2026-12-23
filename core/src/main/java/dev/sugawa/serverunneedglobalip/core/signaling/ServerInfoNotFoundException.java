package dev.sugawa.serverunneedglobalip.core.signaling;

/** Thrown when the server info is not published. */
public class ServerInfoNotFoundException extends SignalingException {
    private static final long serialVersionUID = 1L;

    public ServerInfoNotFoundException(String message) {
        super(message);
    }
}
