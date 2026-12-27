package dev.sugawa.serverunneedglobalip.minecraft.client.mixin;

import dev.sugawa.serverunneedglobalip.minecraft.client.StatusReplay;
import io.netty.channel.Channel;
import io.netty.channel.ChannelHandlerContext;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Skips connecting to the server while a status received over HTTP is replayed. Also makes a cancel
 * safe that comes before the connection is open.
 */
@Mixin(Connection.class)
abstract class ConnectionMixin {
    /** Channel of Netty. Null until the connection is open. */
    @Shadow private Channel channel;

    /** Reason of a disconnect. Null if there was none. */
    @Unique private volatile Component sugDisconnectReason;

    /** Does not take the arguments because they differ between Minecraft versions. */
    @Inject(method = "connectToServer", at = @At("HEAD"), cancellable = true)
    private static void replayStatus(CallbackInfoReturnable<Connection> info) {
        StatusReplay.connection().ifPresent(info::setReturnValue);
    }

    /** Waits for the channel. Minecraft before 1.20.1 crashes if there is none yet. */
    @Inject(method = "disconnect", at = @At("HEAD"), cancellable = true)
    private void waitForChannel(Component reason, CallbackInfo info) {
        sugDisconnectReason = reason;
        if (channel == null) {
            info.cancel();
        }
    }

    /** Disconnects if that was requested before. The method belongs to Netty. */
    @Inject(method = "channelActive", at = @At("TAIL"), remap = false)
    private void disconnectIfRequested(ChannelHandlerContext context, CallbackInfo info) {
        if (sugDisconnectReason != null) {
            disconnect(sugDisconnectReason);
        }
    }

    /** Closes the connection. */
    @Shadow
    public abstract void disconnect(Component reason);
}
