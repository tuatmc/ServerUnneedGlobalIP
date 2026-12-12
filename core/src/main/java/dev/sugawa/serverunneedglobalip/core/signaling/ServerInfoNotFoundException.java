package dev.sugawa.serverunneedglobalip.core.signaling;

/** サーバの情報が公開されていない. */
public class ServerInfoNotFoundException extends SignalingException {
    private static final long serialVersionUID = 1L;

    public ServerInfoNotFoundException(String message) {
        super(message);
    }
}
