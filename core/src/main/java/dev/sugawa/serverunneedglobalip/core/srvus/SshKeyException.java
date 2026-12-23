package dev.sugawa.serverunneedglobalip.core.srvus;

import dev.sugawa.serverunneedglobalip.core.SugException;

/**
 * Thrown when the SSH key cannot be prepared. The message says what to do and does not contain the
 * private key.
 */
public class SshKeyException extends SugException {
    private static final long serialVersionUID = 1L;

    public SshKeyException(String message) {
        super(message);
    }

    public SshKeyException(String message, Throwable cause) {
        super(message, cause);
    }
}
