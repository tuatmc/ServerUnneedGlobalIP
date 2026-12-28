package dev.sugawa.serverunneedglobalip.forge.client.mixin;

import dev.sugawa.serverunneedglobalip.forge.client.StatusReplay;
import dev.sugawa.serverunneedglobalip.forge.client.SugServerPing;
import java.net.UnknownHostException;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.network.ServerPinger;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Fetches the server info instead of the Minecraft ping for servers that this mod handles. */
@Mixin(ServerPinger.class)
abstract class ServerPingerMixin {
    /** Address that needs no lookup. Minecraft looks for an SRV record only without a port. */
    @Unique private static final String NO_LOOKUP = "127.0.0.1:1";

    /**
     * Called on the thread for server list status pings, not on the render thread. The normal
     * status ping is done by calling the same method again.
     */
    @Inject(method = "pingServer", at = @At("HEAD"), cancellable = true)
    private void pingSugServer(ServerData data, Runnable onPersistentDataChange, CallbackInfo info)
            throws UnknownHostException {
        ServerPinger pinger = (ServerPinger) (Object) this;
        if (SugServerPing.pingIfSug(data, () -> pinger.pingServer(data, onPersistentDataChange))) {
            info.cancel();
        }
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
                                    "Lnet/minecraft/client/multiplayer/ServerAddress;parseString(Ljava/lang/String;)Lnet/minecraft/client/multiplayer/ServerAddress;"))
    private String skipLookup(String address) {
        return StatusReplay.isReplaying() ? NO_LOOKUP : address;
    }
}
