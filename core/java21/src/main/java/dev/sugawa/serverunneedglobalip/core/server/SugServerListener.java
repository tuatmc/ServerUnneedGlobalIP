package dev.sugawa.serverunneedglobalip.core.server;

import dev.sugawa.serverunneedglobalip.core.srvus.SrvUsListener;
import java.net.InetSocketAddress;

/**
 * Notifications from {@link SugServer}. They come from several threads, so implementations must not
 * block. The notifications of {@link SrvUsListener} arrive only in SRV_US mode.
 */
public interface SugServerListener extends SrvUsListener {
    /** Called when HTTP mode is ready, at the end of {@link SugServer#start}. */
    void onHttpModeStarted(InetSocketAddress listening);

    /**
     * Called when the path of the key in use could not be written to KEY in the config. The server
     * continues.
     */
    void onKeySaveFailed(String key, Exception cause);

    /**
     * Called when the server is exposed through srv.us but no address with the name in
     * GITHUBLAB_USER was assigned. user is GITHUBLAB_USER and key is KEY in the config.
     */
    void onUserNameMissing(String user, String key);

    /**
     * Called when the server info could not be refreshed. It is retried automatically after a
     * while.
     */
    void onServerInfoFailed(Exception cause);

    /** Called when a player failed to connect. client is the self-reported address. */
    void onConnectFailed(InetSocketAddress client, Exception cause);
}
