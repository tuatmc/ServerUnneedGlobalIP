package dev.sugawa.serverunneedglobalip.forge.server;

import io.netty.channel.Channel;
import io.netty.channel.ChannelFuture;
import java.net.InetSocketAddress;
import java.util.Collection;
import java.util.Optional;

/** Finds the channel that players connect to. */
public final class ListeningChannels {
    private ListeningChannels() {}

    /** Returns the first channel that listens on TCP. The others are only for the local player. */
    public static Optional<Channel> firstTcp(Collection<ChannelFuture> endpoints) {
        return endpoints.stream()
                .map(ChannelFuture::channel)
                .filter(channel -> channel.localAddress() instanceof InetSocketAddress)
                .findFirst();
    }
}
