package dev.sugawa.serverunneedglobalip.minecraft.client.mixin;

import dev.sugawa.serverunneedglobalip.minecraft.client.StatusReplay;
import net.minecraft.network.Connection;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** HTTPで受け取ったstatusを再生する間だけ, サーバにつながない. */
@Mixin(Connection.class)
abstract class ConnectionMixin {
    /** 引数はMinecraftのバージョンで違うので受け取らない. */
    @Inject(method = "connectToServer", at = @At("HEAD"), cancellable = true)
    private static void replayStatus(CallbackInfoReturnable<Connection> info) {
        StatusReplay.connection().ifPresent(info::setReturnValue);
    }
}
