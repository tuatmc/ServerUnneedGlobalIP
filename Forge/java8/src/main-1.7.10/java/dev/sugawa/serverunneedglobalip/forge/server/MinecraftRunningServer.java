package dev.sugawa.serverunneedglobalip.forge.server;

import dev.sugawa.serverunneedglobalip.forge.StatusBuffer;
import dev.sugawa.serverunneedglobalip.minecraft.server.RunningServer;
import io.netty.channel.Channel;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.util.Optional;
import net.minecraft.network.status.server.S00PacketServerInfo;
import net.minecraft.server.MinecraftServer;

/** Dedicated server of Minecraft. */
final class MinecraftRunningServer implements RunningServer {
    /** Server of Minecraft. */
    private final MinecraftServer minecraft;

    MinecraftRunningServer(MinecraftServer minecraft) {
        this.minecraft = minecraft;
    }

    /** Returns the channel that players connect to. Minecraft declares the list without a type. */
    @SuppressWarnings("unchecked")
    static Optional<Channel> listeningChannel(MinecraftServer minecraft) {
        return ListeningChannels.firstTcp(minecraft.getNetworkSystem().endpoints);
    }

    @Override
    public InetSocketAddress tcpAddress() {
        return listeningChannel(minecraft)
                .map(channel -> (InetSocketAddress) channel.localAddress())
                .orElseThrow(() -> new IllegalStateException("Minecraft is not listening on TCP"));
    }

    /** Lets the packet of a normal status ping create the JSON, with what Forge adds. */
    @Override
    public Optional<String> status() {
        StatusBuffer buffer = new StatusBuffer();
        try {
            new S00PacketServerInfo(minecraft.getServerStatusResponse()).writePacketData(buffer);
            return Optional.of(buffer.json());
        } catch (IOException e) {
            return Optional.empty();
        }
    }

    /** After a crash, {@link MinecraftServer#isServerRunning} stays true. */
    @Override
    public boolean isStopping() {
        return !minecraft.isServerRunning() || minecraft.isServerStopped();
    }

    /** Minecraft before 1.20.2 always logs them. */
    @Override
    public boolean logsIps() {
        return true;
    }
}
