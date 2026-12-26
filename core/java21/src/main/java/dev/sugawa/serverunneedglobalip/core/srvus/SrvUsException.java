package dev.sugawa.serverunneedglobalip.core.srvus;

import dev.sugawa.serverunneedglobalip.core.SugException;

/**
 * Thrown when exposing through srv.us fails. The message does not contain the key contents or the
 * user name.
 */
public class SrvUsException extends SugException {
    private static final long serialVersionUID = 1L;

    public SrvUsException(String message) {
        super(message);
    }

    public SrvUsException(String message, Throwable cause) {
        super(message, cause);
    }
}
