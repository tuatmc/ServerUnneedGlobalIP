package dev.sugawa.serverunneedglobalip.core.srvus;

import com.jcraft.jsch.JSchException;
import com.jcraft.jsch.JSchSessionDisconnectException;
import java.util.regex.Pattern;

/** jschの例外を, ログに出してよい文にする. 相手が送った文字列を含むことがある. */
final class FailureReason {
    /** 文の長さの上限. */
    private static final int MAX_LENGTH = 200;

    /** 端末の表示を乱す文字. */
    private static final Pattern UNPRINTABLE = Pattern.compile("[\\p{C}\\p{Zl}\\p{Zp}]");

    private FailureReason() {}

    /** 原因があれば原因の文を使う. */
    static String of(Exception failure) {
        if (failure instanceof JSchSessionDisconnectException disconnect) {
            return "srv.us refused the connection (SSH reason code: "
                    + disconnect.getReasonCode()
                    + ")";
        }
        Throwable cause = failure.getCause() == null ? failure : failure.getCause();
        String text = cause instanceof JSchException ? cause.getMessage() : cause.toString();
        String reason = UNPRINTABLE.matcher(text).replaceAll("?");
        return reason.substring(0, Math.min(reason.length(), MAX_LENGTH));
    }
}
