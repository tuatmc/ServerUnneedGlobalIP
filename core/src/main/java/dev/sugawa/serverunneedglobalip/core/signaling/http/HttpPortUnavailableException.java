package dev.sugawa.serverunneedglobalip.core.signaling.http;

import dev.sugawa.serverunneedglobalip.core.signaling.SignalingException;

/** HTTP_PORTで待ち受けられなかった. */
public class HttpPortUnavailableException extends SignalingException {
    private static final long serialVersionUID = 1L;

    public HttpPortUnavailableException(String message, Throwable cause) {
        super(message, cause);
    }
}
