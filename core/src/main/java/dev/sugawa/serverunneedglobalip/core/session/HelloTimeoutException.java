package dev.sugawa.serverunneedglobalip.core.session;

import dev.sugawa.serverunneedglobalip.core.SugException;

/** Thrown when no HELLO arrived from the peer within the timeout. */
public class HelloTimeoutException extends SugException {
    private static final long serialVersionUID = 1L;

    public HelloTimeoutException(String message) {
        super(message);
    }
}
