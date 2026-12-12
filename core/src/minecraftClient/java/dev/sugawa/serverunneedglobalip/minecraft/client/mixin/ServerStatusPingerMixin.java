package dev.sugawa.serverunneedglobalip.minecraft.client.mixin;

import dev.sugawa.serverunneedglobalip.core.client.SugClient;
import dev.sugawa.serverunneedglobalip.minecraft.client.SugServerPing;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.ServerStatusPinger;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.server.network.EventLoopGroupHolder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** {@code .sug}なら, Minecraftのpingの代わりにサーバの情報を取得する. */
@Mixin(ServerStatusPinger.class)
abstract class ServerStatusPingerMixin {
    /** 描画スレッドではなく, 一覧の問い合わせ用のスレッドで呼ばれる. */
    @Inject(method = "pingServer", at = @At("HEAD"), cancellable = true)
    private void pingSugServer(
            ServerData data,
            Runnable onPersistentDataChange,
            Runnable onPongResponse,
            EventLoopGroupHolder eventLoopGroupHolder,
            CallbackInfo info) {
        String host = ServerAddress.parseString(data.ip).getHost();
        if (SugClient.isSugAddress(host)) {
            info.cancel();
            SugServerPing.ping(data, host);
            onPongResponse.run();
        }
    }
}
