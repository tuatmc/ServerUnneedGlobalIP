package dev.sugawa.serverunneedglobalip.core.signaling;

/** シグナリングサーバの送信制限に達した. */
public class SignalingLimitException extends SignalingException {
    private static final long serialVersionUID = 1L;

    public SignalingLimitException(String message) {
        super(message);
    }
}
