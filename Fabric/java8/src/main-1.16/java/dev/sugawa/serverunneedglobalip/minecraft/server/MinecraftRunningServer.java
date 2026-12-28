package dev.sugawa.serverunneedglobalip.minecraft.server;

import io.netty.handler.codec.EncoderException;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.util.Optional;
import net.minecraft.network.protocol.status.ClientboundStatusResponsePacket;
import net.minecraft.network.protocol.status.ServerStatus;
import net.minecraft.server.MinecraftServer;

/** Dedicated server of Minecraft. */
public final class MinecraftRunningServer implements RunningServer {
    /** Server of Minecraft. */
    private final MinecraftServer minecraft;

    public MinecraftRunningServer(MinecraftServer minecraft) {
        this.minecraft = minecraft;
    }

    @Override
    public InetSocketAddress tcpAddress() {
        return ((TcpListener) minecraft.getConnection()).sugTcpAddress();
    }

    @Override
    public Optional<String> status() {
        return Optional.ofNullable(minecraft.getStatus())
                .filter(status -> minecraft.repliesToStatus())
                .flatMap(MinecraftRunningServer::toJson);
    }

    /** After a crash, {@link MinecraftServer#isRunning} stays true. */
    @Override
    public boolean isStopping() {
        return !minecraft.isRunning() || minecraft.isStopped();
    }

    /** Minecraft before 1.20.2 always logs them. */
    @Override
    public boolean logsIps() {
        return true;
    }

    /** Lets the packet of a normal status ping create the JSON. Empty if it cannot. */
    private static Optional<String> toJson(ServerStatus status) {
        TextCapture text = new TextCapture();
        try {
            new ClientboundStatusResponsePacket(status).write(text);
            return Optional.of(text.captured());
        } catch (EncoderException | IOException e) {
            return Optional.empty();
        }
    }
}
