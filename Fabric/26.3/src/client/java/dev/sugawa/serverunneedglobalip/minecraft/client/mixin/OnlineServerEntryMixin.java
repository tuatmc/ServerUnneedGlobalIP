package dev.sugawa.serverunneedglobalip.minecraft.client.mixin;

import dev.sugawa.serverunneedglobalip.core.client.SugClient;
import net.minecraft.client.gui.screens.multiplayer.ServerSelectionList;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** {@code .sug}ではpingを測らないので, 一覧に表示しない. */
@Mixin(ServerSelectionList.OnlineServerEntry.class)
abstract class OnlineServerEntryMixin {
    /** 表示するサーバ. */
    @Shadow @Final private ServerData serverData;

    /** 状態のアイコン. nullなら表示しない. */
    @Shadow private Identifier statusIcon;

    /** アイコンに重ねたときの説明. nullなら表示しない. */
    @Shadow private Component statusIconTooltip;

    /** 問い合わせに成功したときのpingを消す. 他の状態のアイコンは残す. */
    @Inject(method = "refreshStatus", at = @At("TAIL"))
    private void hidePing(CallbackInfo info) {
        if (serverData.state() == ServerData.State.SUCCESSFUL
                && SugClient.isSugAddress(ServerAddress.parseString(serverData.ip).getHost())) {
            statusIcon = null;
            statusIconTooltip = null;
        }
    }
}
