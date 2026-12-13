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

/** このModが扱うサーバなら, Minecraftのpingの代わりにサーバの情報を取得する. 引数がMinecraftのバージョンで違う. */
@Mixin(ServerStatusPinger.class)
abstract class ServerStatusPingerMixin {
    /** 描画スレッドではなく, 一覧の問い合わせ用のスレッドで呼ばれる. 通常の問い合わせは, 同じメソッドを呼び直して行う. */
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
