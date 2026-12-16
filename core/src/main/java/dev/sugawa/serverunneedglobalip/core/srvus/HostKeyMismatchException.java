package dev.sugawa.serverunneedglobalip.core.srvus;

/** srv.usのホスト鍵が保存したものと違う. つなぎ直してはいけない. */
final class HostKeyMismatchException extends SrvUsException {
    private static final long serialVersionUID = 1L;

    HostKeyMismatchException(String message) {
        super(message);
    }
}
