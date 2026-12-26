package dev.sugawa.serverunneedglobalip.forge.client.mixin;

import dev.sugawa.serverunneedglobalip.forge.client.StatusReplay;
import net.minecraft.network.NetworkManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Skips connecting to the server, but only while a status received over HTTP is replayed. */
@Mixin(NetworkManager.class)
abstract class NetworkManagerMixin {
    /** Does not take the arguments because they differ between Minecraft versions. */
    @Inject(method = "connectToServer", at = @At("HEAD"), cancellable = true)
    private static void replayStatus(CallbackInfoReturnable<NetworkManager> info) {
        StatusReplay.connection().ifPresent(info::setReturnValue);
    }
}
