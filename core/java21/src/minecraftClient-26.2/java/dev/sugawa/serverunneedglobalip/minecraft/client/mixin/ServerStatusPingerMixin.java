package dev.sugawa.serverunneedglobalip.minecraft.client.mixin;

import dev.sugawa.serverunneedglobalip.minecraft.client.StatusReplay;
import dev.sugawa.serverunneedglobalip.minecraft.client.SugServerPing;
import java.net.UnknownHostException;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.ServerStatusPinger;
import net.minecraft.server.network.EventLoopGroupHolder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Fetches the server info instead of the Minecraft ping for servers that this mod handles. The
 * parameters differ between Minecraft versions.
 */
@Mixin(ServerStatusPinger.class)
abstract class ServerStatusPingerMixin {
    /** Address that needs no lookup. Minecraft looks for an SRV record only without a port. */
    @Unique private static final String NO_LOOKUP = "127.0.0.1:1";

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

    /** Called when Minecraft found no address for the server. */
    @Inject(
            method = "pingServer",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/client/multiplayer/ServerStatusPinger;onPingFailed(Lnet/minecraft/network/chat/Component;Lnet/minecraft/client/multiplayer/ServerData;)V"))
    private void failForUnknownTarget(
            ServerData data,
            Runnable onPersistentDataChange,
            Runnable onPongResponse,
            EventLoopGroupHolder eventLoopGroupHolder,
            CallbackInfo info)
            throws UnknownHostException {
        SugServerPing.failIfTargetIsUnknown(data);
    }

    /**
     * Looks up nothing while a status received over HTTP is replayed. The SRV record of the host
     * may lead to a name that does not exist, and the status would not be shown.
     */
    @ModifyArg(
            method = "pingServer",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/client/multiplayer/resolver/ServerAddress;parseString(Ljava/lang/String;)Lnet/minecraft/client/multiplayer/resolver/ServerAddress;"))
    private String skipLookup(String address) {
        return StatusReplay.isReplaying() ? NO_LOOKUP : address;
    }
}
