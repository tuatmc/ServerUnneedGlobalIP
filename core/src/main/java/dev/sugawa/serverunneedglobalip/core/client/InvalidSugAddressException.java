package dev.sugawa.serverunneedglobalip.core.client;

import dev.sugawa.serverunneedglobalip.core.SugException;

/** {@code <TOPIC>.sug}の形式ではないアドレス. */
public class InvalidSugAddressException extends SugException {
    private static final long serialVersionUID = 1L;

    public InvalidSugAddressException(String message) {
        super(message);
    }
}
