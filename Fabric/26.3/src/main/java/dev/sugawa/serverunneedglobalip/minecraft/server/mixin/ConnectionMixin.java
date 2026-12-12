package dev.sugawa.serverunneedglobalip.minecraft.server.mixin;

import dev.sugawa.serverunneedglobalip.minecraft.server.ActualAddresses;
import io.netty.channel.ChannelHandlerContext;
import java.net.SocketAddress;
import net.minecraft.network.Connection;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 接続元をプレイヤーの実際のIPにする. */
@Mixin(Connection.class)
abstract class ConnectionMixin {
    /** 接続元. IP BANやログなど, IPを見る処理はこの値を読む. */
    @Shadow private SocketAddress address;

    /** 接続の開始時に1回だけ置き換える. */
    @Inject(method = "channelActive", at = @At("TAIL"))
    private void useActualAddress(ChannelHandlerContext context, CallbackInfo info) {
        address = ActualAddresses.resolve(address);
    }
}
