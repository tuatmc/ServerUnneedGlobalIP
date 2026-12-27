package dev.sugawa.serverunneedglobalip.forge.client.mixin;

import dev.sugawa.serverunneedglobalip.minecraft.client.HttpModeServers;
import net.minecraft.client.gui.screen.ServerSelectionList;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.util.SharedConstants;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

/** Removes the unmeasured ping from entries that this mod connects to. */
@Mixin(ServerSelectionList.NormalEntry.class)
abstract class NormalEntryMixin {
    /** Distance that moves the icon out of the screen, where the mouse cannot reach it either. */
    @Unique private static final int OUTSIDE = -100000;

    /** Server to show. */
    @Shadow @Final private ServerData serverData;

    /**
     * Changes the distance of the ping icon from the right edge. The number 15 is used for the
     * player count first, then for the icon and for its tooltip.
     */
    @ModifyConstant(
            method = "render",
            constant = {
                @Constant(intValue = 15, ordinal = 1),
                @Constant(intValue = 15, ordinal = 2)
            })
    private int hideUnmeasuredPing(int distance) {
        return showsUnmeasuredPing() ? OUTSIDE : distance;
    }

    /** The icons of other states are kept: pinging, no connection and incompatible version. */
    @Unique
    private boolean showsUnmeasuredPing() {
        return serverData.ping >= 0
                && serverData.protocol == SharedConstants.getCurrentVersion().getProtocolVersion()
                && HttpModeServers.contains(serverData.ip);
    }
}
