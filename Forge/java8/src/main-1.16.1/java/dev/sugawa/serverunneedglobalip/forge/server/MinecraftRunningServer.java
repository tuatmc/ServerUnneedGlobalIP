package dev.sugawa.serverunneedglobalip.forge.server;

import dev.sugawa.serverunneedglobalip.minecraft.server.ActualAddresses;
import dev.sugawa.serverunneedglobalip.minecraft.server.RunningServer;
import io.netty.channel.Channel;
import io.netty.handler.codec.EncoderException;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.util.Optional;
import net.minecraft.network.NetworkManager;
import net.minecraft.network.ServerStatusResponse;
import net.minecraft.network.status.server.SServerInfoPacket;
import net.minecraft.server.MinecraftServer;

/** Dedicated server of Minecraft. */
final class MinecraftRunningServer implements RunningServer {
    /** Server of Minecraft. */
    private final MinecraftServer minecraft;

    MinecraftRunningServer(MinecraftServer minecraft) {
        this.minecraft = minecraft;
    }

    /**
     * Makes Minecraft see the actual IPs of the players that connect from now on. Call after
     * Minecraft starts listening.
     */
    void showActualAddresses() {
        listeningChannel()
                .ifPresent(channel ->
                        AcceptedConnections.watch(
                                channel, MinecraftRunningServer::useActualAddress));
    }

    @Override
    public InetSocketAddress tcpAddress() {
        return listeningChannel()
                .map(channel -> (InetSocketAddress) channel.localAddress())
                .orElseThrow(() -> new IllegalStateException("Minecraft is not listening on TCP"));
    }

    /** The method without a name returns whether enable-status is on in server.properties. */
    @Override
    public Optional<String> status() {
        return Optional.ofNullable(minecraft.getServerStatusResponse())
                .filter(status -> minecraft.func_230541_aj_())
                .flatMap(MinecraftRunningServer::toJson);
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

    /** Returns the channel that players connect to. */
    private Optional<Channel> listeningChannel() {
        return ListeningChannels.firstTcp(minecraft.getNetworkSystem().endpoints);
    }

    /** Code that looks at the IP, such as IP bans and logs, reads the changed value. */
    private static void useActualAddress(Channel channel) {
        NetworkManager connection = channel.pipeline().get(NetworkManager.class);
        if (connection != null) {
            connection.socketAddress = ActualAddresses.resolve(connection.socketAddress);
        }
    }

    /** Lets the packet of a normal status ping create the JSON. Empty if it cannot. */
    private static Optional<String> toJson(ServerStatusResponse status) {
        TextCapture text = new TextCapture();
        try {
            new SServerInfoPacket(status).writePacketData(text);
            return Optional.of(text.captured());
        } catch (EncoderException | IOException e) {
            return Optional.empty();
        }
    }
}
