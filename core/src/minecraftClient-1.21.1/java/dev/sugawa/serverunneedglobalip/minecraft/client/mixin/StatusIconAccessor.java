package dev.sugawa.serverunneedglobalip.minecraft.client.mixin;

import net.minecraft.client.gui.screens.multiplayer.ServerSelectionList;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Status icon of a server list entry. The type differs between Minecraft versions. */
@Mixin(ServerSelectionList.OnlineServerEntry.class)
interface StatusIconAccessor {
    /** Changes the icon. Not shown if null. */
    @Accessor
    void setStatusIcon(ResourceLocation icon);
}
