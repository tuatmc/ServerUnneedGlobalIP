package dev.sugawa.serverunneedglobalip.core.stun;

import dev.sugawa.serverunneedglobalip.core.SugException;

/** Thrown when the global address cannot be obtained from a STUN server. */
public class StunConnectionFaildException extends SugException {
    private static final long serialVersionUID = 1L;

    public StunConnectionFaildException(String message) {
        super(message);
    }

    public StunConnectionFaildException(String message, Throwable cause) {
        super(message, cause);
    }
}
