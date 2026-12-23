package dev.sugawa.serverunneedglobalip.minecraft.client.mixin;

import dev.sugawa.serverunneedglobalip.minecraft.client.SugServerPing;
import java.net.UnknownHostException;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.ServerStatusPinger;
import net.minecraft.server.network.EventLoopGroupHolder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Fetches the server info instead of the Minecraft ping for servers that this mod handles. The
 * parameters differ between Minecraft versions.
 */
@Mixin(ServerStatusPinger.class)
abstract class ServerStatusPingerMixin {
    /**
     * Called on the thread for server list status pings, not on the render thread. The normal
     * status ping is done by calling the same method again.
     */
    @Inject(method = "pingServer", at = @At("HEAD"), cancellable = true)
    private void pingSugServer(
            ServerData data,
            Runnable onPersistentDataChange,
            Runnable onPongResponse,
            EventLoopGroupHolder eventLoopGroupHolder,
            CallbackInfo info)
            throws UnknownHostException {
        ServerStatusPinger pinger = (ServerStatusPinger) (Object) this;
        if (SugServerPing.pingIfSug(
                data,
                onPongResponse,
                () ->
                        pinger.pingServer(
                                data,
                                onPersistentDataChange,
                                onPongResponse,
                                eventLoopGroupHolder))) {
            info.cancel();
        }
    }
}
