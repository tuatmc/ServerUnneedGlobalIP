package dev.sugawa.serverunneedglobalip.minecraft.server.mixin;

import dev.sugawa.serverunneedglobalip.fabric.server.SugServerMod;
import dev.sugawa.serverunneedglobalip.minecraft.server.MinecraftRunningServer;
import net.minecraft.server.MinecraftServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Reports the start and stop of the server. Fabric API has no events for them before 1.16. */
@Mixin(MinecraftServer.class)
abstract class MinecraftServerMixin {
    /** The first thing after the server has started is to read its icon. */
    @Inject(
            method = "run",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/server/MinecraftServer;updateStatusIcon(Lnet/minecraft/network/protocol/status/ServerStatus;)V"))
    private void reportStarted(CallbackInfo info) {
        SugServerMod.lifecycle().start(new MinecraftRunningServer((MinecraftServer) (Object) this));
    }

    /** Also called after a crash. */
    @Inject(method = "stopServer", at = @At("HEAD"))
    private void reportStopping(CallbackInfo info) {
        SugServerMod.lifecycle().stopAccepting();
    }

    /** The players are disconnected by then. */
    @Inject(method = "stopServer", at = @At("TAIL"))
    private void reportStopped(CallbackInfo info) {
        SugServerMod.lifecycle().stop();
    }
}
