package dev.sugawa.serverunneedglobalip.forge.server;

import io.netty.channel.Channel;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelInboundHandlerAdapter;
import java.util.function.Consumer;

/**
 * Watches a listening channel for new connections. Forge before 1.16.2 does not ship Mixin, so this
 * is how the mod can change a connection after Minecraft prepared it.
 */
public final class AcceptedConnections extends ChannelInboundHandlerAdapter {
    /** Called with each accepted channel. */
    private final Consumer<Channel> onPrepared;

    private AcceptedConnections(Consumer<Channel> onPrepared) {
        this.onPrepared = onPrepared;
    }

    /**
     * Starts to watch.
     *
     * @param listening listening channel of Minecraft
     * @param onPrepared called on the thread of the connection, after Minecraft handled its start
     *     and before it reads anything
     */
    public static void watch(Channel listening, Consumer<Channel> onPrepared) {
        listening.pipeline().addFirst("sug_accepted", new AcceptedConnections(onPrepared));
    }

    /** Receives an accepted channel. Minecraft adds its own handlers to it only after this. */
    @Override
    public void channelRead(ChannelHandlerContext context, Object accepted) {
        if (accepted instanceof Channel) {
            ((Channel) accepted).pipeline().addLast("sug_prepared", new AfterStart());
        }
        context.fireChannelRead(accepted);
    }

    /** First handler of an accepted channel. Removes itself when the connection started. */
    private final class AfterStart extends ChannelInboundHandlerAdapter {
        /** Lets the handlers of Minecraft run first. */
        @Override
        public void channelActive(ChannelHandlerContext context) {
            context.fireChannelActive();
            context.pipeline().remove(this);
            onPrepared.accept(context.channel());
        }
    }
}
