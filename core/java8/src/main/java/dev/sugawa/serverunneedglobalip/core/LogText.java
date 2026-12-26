package dev.sugawa.serverunneedglobalip.core;

/**
 * Makes text safe for log messages, because log4j before 2.15 evaluates <code>${...}</code> in
 * them. Callers that log the message of an exception thrown by the core must pass it through this
 * class.
 */
public final class LogText {
    /** Not instantiable. */
    private LogText() {}

    /** Returns the text with every <code>$</code> replaced, so that no pattern can form. */
    public static String of(Object text) {
        return String.valueOf(text).replace('$', '_');
    }
}
