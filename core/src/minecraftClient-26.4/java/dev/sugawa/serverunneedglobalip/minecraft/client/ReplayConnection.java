package dev.sugawa.serverunneedglobalip.minecraft.client;

import net.minecraft.network.Connection;
import net.minecraft.network.ServerConnectionDetails;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.status.ClientStatusPacketListener;
import net.minecraft.network.protocol.status.ClientboundStatusResponsePacket;

/** つながずに, 用意した応答だけを返す接続. 送ったパケットは捨てられる. 問い合わせを始めるメソッドの引数がMinecraftのバージョンで違う. */
final class ReplayConnection extends Connection {
    /** 返す応答. */
    private final ClientboundStatusResponsePacket response;

    ReplayConnection(ClientboundStatusResponsePacket response) {
        super(PacketFlow.CLIENTBOUND);
        this.response = response;
    }

    /** 問い合わせを始める代わりに, すぐに応答を渡す. */
    @Override
    public void initiateServerboundStatusConnection(
            ServerConnectionDetails server, ClientStatusPacketListener listener) {
        listener.handleStatusResponse(response);
    }
}
