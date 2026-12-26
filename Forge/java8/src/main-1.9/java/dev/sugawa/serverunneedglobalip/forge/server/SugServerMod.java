package dev.sugawa.serverunneedglobalip.forge.server;

import dev.sugawa.serverunneedglobalip.minecraft.server.ActualAddresses;
import dev.sugawa.serverunneedglobalip.minecraft.server.SugServerLifecycle;
import io.netty.channel.Channel;
import java.nio.file.Path;
import net.minecraft.network.NetworkManager;
import net.minecraft.server.MinecraftServer;

/** Dedicated server part of the mod. */
public final class SugServerMod {
    /** Runs the mod. */
    private final SugServerLifecycle lifecycle;

    /** Creates it for the game directory that contains the config directory. */
    public SugServerMod(Path configDirectory) {
        Path directory = configDirectory.toAbsolutePath().normalize();
        lifecycle = new SugServerLifecycle(directory, directory.getParent());
    }

    /** Call after Minecraft listens. */
    public void start(MinecraftServer minecraft) {
        MinecraftRunningServer.listeningChannel(minecraft)
                .ifPresent(channel ->
                        AcceptedConnections.watch(channel, SugServerMod::useActualAddress));
        lifecycle.start(new MinecraftRunningServer(minecraft));
    }

    /** Refuses new players. */
    public void stopAccepting() {
        lifecycle.stopAccepting();
    }

    /** Call after the players are disconnected. */
    public void stop() {
        lifecycle.stop();
    }

    /**
     * Changes the source address of a connection to the actual IP of the player. Code that looks at
     * the IP, such as IP bans and logs, reads this value.
     */
    private static void useActualAddress(Channel channel) {
        NetworkManager connection = channel.pipeline().get(NetworkManager.class);
        // Another mod may have replaced it
        if (connection != null) {
            connection.socketAddress = ActualAddresses.resolve(connection.socketAddress);
        }
    }
}
