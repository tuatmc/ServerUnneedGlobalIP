package dev.sugawa.serverunneedglobalip.core.signaling;

/** 制限時間内にサーバからresponseが届かなかった. */
public class ResponseTimeoutException extends SignalingException {
    private static final long serialVersionUID = 1L;

    public ResponseTimeoutException(String message) {
        super(message);
    }
}
