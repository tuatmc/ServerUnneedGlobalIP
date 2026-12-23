package dev.sugawa.serverunneedglobalip.minecraft.client.mixin;

import dev.sugawa.serverunneedglobalip.minecraft.client.StatusReplay;
import net.minecraft.network.Connection;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Skips connecting to the server, but only while a status received over HTTP is replayed. */
@Mixin(Connection.class)
abstract class ConnectionMixin {
    /** Does not take the arguments because they differ between Minecraft versions. */
    @Inject(method = "connectToServer", at = @At("HEAD"), cancellable = true)
    private static void replayStatus(CallbackInfoReturnable<Connection> info) {
        StatusReplay.connection().ifPresent(info::setReturnValue);
    }
}
