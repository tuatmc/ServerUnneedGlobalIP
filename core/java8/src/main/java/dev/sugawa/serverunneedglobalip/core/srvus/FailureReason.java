package dev.sugawa.serverunneedglobalip.core.srvus;

import com.jcraft.jsch.JSchException;
import com.jcraft.jsch.JSchSessionDisconnectException;
import java.util.regex.Pattern;

/**
 * Conversion of jsch exceptions into text that may be logged. The exceptions can contain strings
 * sent by the peer.
 */
final class FailureReason {
    /** Maximum length of the text. */
    private static final int MAX_LENGTH = 200;

    /** Characters that disturb the terminal display. */
    private static final Pattern UNPRINTABLE = Pattern.compile("[\\p{C}\\p{Zl}\\p{Zp}]");

    private FailureReason() {}

    /** Returns the text of the cause, or of the exception itself if there is no cause. */
    static String of(Exception failure) {
        if (failure instanceof JSchSessionDisconnectException) {
            return "srv.us refused the connection (SSH reason code: "
                    + ((JSchSessionDisconnectException) failure).getReasonCode()
                    + ")";
        }
        Throwable cause = failure.getCause() == null ? failure : failure.getCause();
        String text = cause instanceof JSchException ? cause.getMessage() : cause.toString();
        String reason = UNPRINTABLE.matcher(text).replaceAll("?");
        return reason.substring(0, Math.min(reason.length(), MAX_LENGTH));
    }
}
