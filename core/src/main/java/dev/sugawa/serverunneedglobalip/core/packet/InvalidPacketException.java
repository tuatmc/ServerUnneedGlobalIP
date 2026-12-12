package dev.sugawa.serverunneedglobalip.core.packet;

import dev.sugawa.serverunneedglobalip.core.SugException;

/** 仕様に合わないパケットを受け取ったときの例外. */
public class InvalidPacketException extends SugException {
    private static final long serialVersionUID = 1L;

    /**
     * 理由を指定して作る.
     *
     * @param message 拒否した理由
     */
    public InvalidPacketException(String message) {
        super(message);
    }
}
