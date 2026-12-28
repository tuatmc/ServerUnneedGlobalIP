package dev.sugawa.serverunneedglobalip.forge.server.mixin;

import dev.sugawa.serverunneedglobalip.minecraft.server.ActualAddresses;
import io.netty.channel.ChannelHandlerContext;
import java.net.SocketAddress;
import net.minecraft.network.NetworkManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Changes the source address to the actual IP of the player. */
@Mixin(NetworkManager.class)
abstract class NetworkManagerMixin {
    /** Source address. Code that looks at the IP, such as IP bans and logs, reads this value. */
    @Shadow private SocketAddress address;

    /**
     * Replaces the address only once, when the connection starts. The method belongs to Netty, so
     * its name is never changed.
     */
    @Inject(method = "channelActive", at = @At("TAIL"), remap = false)
    private void useActualAddress(ChannelHandlerContext context, CallbackInfo info) {
        address = ActualAddresses.resolve(address);
    }
}
