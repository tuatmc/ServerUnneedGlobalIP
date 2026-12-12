package dev.sugawa.serverunneedglobalip.core.session;

import dev.sugawa.serverunneedglobalip.core.SugException;

/** 制限時間内に相手からHELLOが届かなかった. */
public class HelloTimeoutException extends SugException {
    private static final long serialVersionUID = 1L;

    public HelloTimeoutException(String message) {
        super(message);
    }
}
