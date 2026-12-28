package dev.sugawa.serverunneedglobalip.minecraft.client;

import net.minecraft.network.Connection;
import net.minecraft.network.ServerConnectionDetails;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.status.ClientStatusPacketListener;
import net.minecraft.network.protocol.status.ClientboundStatusResponsePacket;

/**
 * Connection that only returns the prepared response, without connecting. Sent packets are
 * discarded. The parameters of the method that starts the status ping differ between Minecraft
 * versions.
 */
final class ReplayConnection extends Connection {
    /** Response to return. */
    private final ClientboundStatusResponsePacket response;

    ReplayConnection(ClientboundStatusResponsePacket response) {
        super(PacketFlow.CLIENTBOUND);
        this.response = response;
    }

    /** Passes the response at once instead of starting the status ping. */
    @Override
    public void initiateServerboundStatusConnection(
            ServerConnectionDetails server, ClientStatusPacketListener listener) {
        listener.handleStatusResponse(response);
    }
}
