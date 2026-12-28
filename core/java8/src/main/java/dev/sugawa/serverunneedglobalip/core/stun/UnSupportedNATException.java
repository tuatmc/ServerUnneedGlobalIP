package dev.sugawa.serverunneedglobalip.core.stun;

import dev.sugawa.serverunneedglobalip.core.SugException;

/** Thrown when hole punching is impossible because of a symmetric NAT. */
public class UnSupportedNATException extends SugException {
    private static final long serialVersionUID = 1L;

    public UnSupportedNATException(String message) {
        super(message);
    }
}
