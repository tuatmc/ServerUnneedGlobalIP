package dev.sugawa.serverunneedglobalip.core.srvus;

import dev.sugawa.serverunneedglobalip.core.SugException;

/** srv.usを通して公開できない. 文に鍵の中身とユーザー名を含まない. */
public class SrvUsException extends SugException {
    private static final long serialVersionUID = 1L;

    public SrvUsException(String message) {
        super(message);
    }

    public SrvUsException(String message, Throwable cause) {
        super(message, cause);
    }
}
