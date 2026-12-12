package dev.sugawa.serverunneedglobalip.core;

/** coreが投げる検査例外の基底. */
public class SugException extends Exception {
    private static final long serialVersionUID = 1L;

    public SugException(String message) {
        super(message);
    }

    public SugException(String message, Throwable cause) {
        super(message, cause);
    }
}
