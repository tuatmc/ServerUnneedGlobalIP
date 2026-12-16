package dev.sugawa.serverunneedglobalip.core.srvus;

import dev.sugawa.serverunneedglobalip.core.SugException;

/** SSHの鍵を用意できなかった. 文に対処を含み, 秘密鍵の中身は含まない. */
public class SshKeyException extends SugException {
    private static final long serialVersionUID = 1L;

    public SshKeyException(String message) {
        super(message);
    }

    public SshKeyException(String message, Throwable cause) {
        super(message, cause);
    }
}
