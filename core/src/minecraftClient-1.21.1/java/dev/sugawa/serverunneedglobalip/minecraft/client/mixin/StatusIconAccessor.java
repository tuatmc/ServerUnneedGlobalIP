package dev.sugawa.serverunneedglobalip.minecraft.client.mixin;

import net.minecraft.client.gui.screens.multiplayer.ServerSelectionList;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** サーバ一覧の項目の, 状態のアイコン. 型がMinecraftのバージョンで違う. */
@Mixin(ServerSelectionList.OnlineServerEntry.class)
interface StatusIconAccessor {
    /** アイコンを変える. nullなら表示しない. */
    @Accessor
    void setStatusIcon(ResourceLocation icon);
}
