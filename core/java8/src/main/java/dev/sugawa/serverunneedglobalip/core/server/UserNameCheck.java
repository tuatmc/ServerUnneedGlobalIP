package dev.sugawa.serverunneedglobalip.core.server;

import dev.sugawa.serverunneedglobalip.core.srvus.SrvUsAddresses;
import dev.sugawa.serverunneedglobalip.core.srvus.SrvUsException;
import dev.sugawa.serverunneedglobalip.core.srvus.SrvUsListener;

/**
 * Passes notifications through. If no address with the user name was assigned, reports it after the
 * server is exposed.
 */
final class UserNameCheck implements SrvUsListener {
    /** Receives the notifications. */
    private final SugServerListener listener;

    /** GITHUBLAB_USER in the config. */
    private final String user;

    /** KEY in the config. */
    private final String key;

    UserNameCheck(SugServerListener listener, String user, String key) {
        this.listener = listener;
        this.user = user;
        this.key = key;
    }

    /** Reports that the server is exposed, then checks the addresses. */
    @Override
    public void onPublished(SrvUsAddresses addresses) {
        listener.onPublished(addresses);
        if (!addresses.hasUserName()) {
            listener.onUserNameMissing(user, key);
        }
    }

    /** Passes the notification through. */
    @Override
    public void onReconnected() {
        listener.onReconnected();
    }

    /** Passes the notification through. */
    @Override
    public void onDisconnected(SrvUsException cause) {
        listener.onDisconnected(cause);
    }

    /** Passes the notification through. */
    @Override
    public void onHostKeyMismatch(SrvUsException cause) {
        listener.onHostKeyMismatch(cause);
    }
}
