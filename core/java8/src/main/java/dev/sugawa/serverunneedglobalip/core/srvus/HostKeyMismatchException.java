package dev.sugawa.serverunneedglobalip.core.srvus;

/** Thrown when the srv.us host key differs from the saved one. Do not reconnect. */
final class HostKeyMismatchException extends SrvUsException {
    private static final long serialVersionUID = 1L;

    HostKeyMismatchException(String message) {
        super(message);
    }
}
