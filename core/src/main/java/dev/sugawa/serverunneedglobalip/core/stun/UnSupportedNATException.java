package dev.sugawa.serverunneedglobalip.core.stun;

import dev.sugawa.serverunneedglobalip.core.SugException;

/** シンメトリックNATなのでhole punchingできない. */
public class UnSupportedNATException extends SugException {
    private static final long serialVersionUID = 1L;

    public UnSupportedNATException(String message) {
        super(message);
    }
}
