package dev.sugawa.serverunneedglobalip.forge.server.mixin;

import dev.sugawa.serverunneedglobalip.minecraft.server.TcpListener;
import io.netty.channel.ChannelFuture;
import java.net.InetSocketAddress;
import java.util.List;
import net.minecraft.network.NetworkSystem;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

/** Makes the listening address available. */
@Mixin(NetworkSystem.class)
abstract class NetworkSystemMixin implements TcpListener {
    /** Listening channels. */
    @Shadow @Final private List<ChannelFuture> channels;

    /** Returns the address of the first TCP channel. */
    @Override
    public InetSocketAddress sugTcpAddress() {
        return channels.stream()
                .map(future -> future.channel().localAddress())
                .filter(InetSocketAddress.class::isInstance)
                .map(InetSocketAddress.class::cast)
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("Minecraft is not listening on TCP"));
    }
}
