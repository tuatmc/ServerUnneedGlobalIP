package dev.sugawa.serverunneedglobalip.core.signaling.http;

import dev.sugawa.serverunneedglobalip.core.signaling.SignalingException;

/** Thrown when listening on HTTP_PORT fails. */
public class HttpPortUnavailableException extends SignalingException {
    private static final long serialVersionUID = 1L;

    public HttpPortUnavailableException(String message, Throwable cause) {
        super(message, cause);
    }
}
