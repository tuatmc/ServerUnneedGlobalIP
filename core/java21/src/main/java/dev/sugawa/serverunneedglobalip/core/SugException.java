package dev.sugawa.serverunneedglobalip.core;

/** Base class of the checked exceptions that core throws. */
public class SugException extends Exception {
    private static final long serialVersionUID = 1L;

    public SugException(String message) {
        super(message);
    }

    public SugException(String message, Throwable cause) {
        super(message, cause);
    }
}
