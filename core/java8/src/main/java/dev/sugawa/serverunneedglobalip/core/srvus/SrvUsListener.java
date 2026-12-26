package dev.sugawa.serverunneedglobalip.core.srvus;

/**
 * Notifications from {@link SrvUsTunnel}. Called in order on the tunnel thread, so they must not
 * block.
 *
 * <p>An event that happens at the same time as closing may arrive once after closing.
 */
public interface SrvUsListener {
    /**
     * Called when the HTTP listener is exposed: on the first connection, and when the addresses
     * change on a reconnection.
     */
    void onPublished(SrvUsAddresses addresses);

    /** Called after reconnecting with the same addresses as before. */
    void onReconnected();

    /**
     * Called when the connection cannot be made or is lost. Reconnection is automatic. Called only
     * for the first of consecutive failures.
     */
    void onDisconnected(SrvUsException cause);

    /**
     * Called when reconnecting stops because the host key differs from the saved one. The message
     * says what to do.
     */
    void onHostKeyMismatch(SrvUsException cause);
}
