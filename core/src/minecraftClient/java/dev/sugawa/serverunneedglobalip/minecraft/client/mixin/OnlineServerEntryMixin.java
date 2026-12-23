package dev.sugawa.serverunneedglobalip.minecraft.client.mixin;

import dev.sugawa.serverunneedglobalip.minecraft.client.HttpModeServers;
import net.minecraft.client.gui.screens.multiplayer.ServerSelectionList;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Removes the unmeasured ping from entries that this mod connects to. */
@Mixin(ServerSelectionList.OnlineServerEntry.class)
abstract class OnlineServerEntryMixin {
    /** Server to show. */
    @Shadow @Final private ServerData serverData;

    /** Tooltip of the icon. Not shown if null. */
    @Shadow private Component statusIconTooltip;

    /**
     * Removes the ping shown when the status ping succeeded. The icons of other states are kept.
     */
    @Inject(method = "refreshStatus", at = @At("TAIL"))
    private void showSugStatus(CallbackInfo info) {
        if (!HttpModeServers.contains(serverData.ip)) {
            return;
        }
        if (serverData.state() == ServerData.State.SUCCESSFUL) {
            ((StatusIconAccessor) this).setStatusIcon(null);
            statusIconTooltip = null;
        }
    }
}
