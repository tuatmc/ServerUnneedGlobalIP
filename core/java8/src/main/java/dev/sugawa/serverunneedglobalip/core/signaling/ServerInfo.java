package dev.sugawa.serverunneedglobalip.core.signaling;

import java.util.Optional;

/** Server info used for the server list display and for connecting. */
public final class ServerInfo {
    /** Addresses of the server. */
    private final ServerAddresses addresses;

    /**
     * JSON that Minecraft returns for a normal status ping, or empty if the server does not return
     * it.
     */
    private final Optional<String> status;

    public ServerInfo(ServerAddresses addresses, Optional<String> status) {
        this.addresses = addresses;
        this.status = status;
    }

    /** Returns the addresses of the server. */
    public ServerAddresses addresses() {
        return addresses;
    }

    /** Returns the JSON for a normal status ping, or empty if the server does not return it. */
    public Optional<String> status() {
        return status;
    }
}
