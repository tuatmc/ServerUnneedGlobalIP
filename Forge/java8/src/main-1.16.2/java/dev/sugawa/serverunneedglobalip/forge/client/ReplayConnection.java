package dev.sugawa.serverunneedglobalip.forge.client;

import net.minecraft.client.network.status.IClientStatusNetHandler;
import net.minecraft.network.INetHandler;
import net.minecraft.network.NetworkManager;
import net.minecraft.network.PacketDirection;
import net.minecraft.network.status.server.SServerInfoPacket;

/**
 * Connection that only returns the prepared response, without connecting. Sent packets are
 * discarded. The method that starts the status ping differs between Minecraft versions.
 */
final class ReplayConnection extends NetworkManager {
    /** Response to return. */
    private final SServerInfoPacket response;

    ReplayConnection(SServerInfoPacket response) {
        super(PacketDirection.CLIENTBOUND);
        this.response = response;
    }

    /** Passes the response at once to the listener of the status ping. */
    @Override
    public void setListener(INetHandler listener) {
        ((IClientStatusNetHandler) listener).handleStatusResponse(response);
    }
}
