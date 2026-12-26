package dev.sugawa.serverunneedglobalip.minecraft.client.mixin;

import dev.sugawa.serverunneedglobalip.minecraft.client.AddressProperties;
import dev.sugawa.serverunneedglobalip.minecraft.client.HttpModeServers;
import dev.sugawa.serverunneedglobalip.minecraft.client.ScreenSwitcher;
import dev.sugawa.serverunneedglobalip.minecraft.client.SugConnector;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.DisconnectedScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.TransferState;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Prepares the destination before the vanilla connection if the server list found the server to be
 * exposed over https.
 */
@Mixin(ConnectScreen.class)
abstract class ConnectScreenMixin extends Screen {
    /** Screen to return to. */
    @Shadow @Final private Screen parent;

    /** Title of the error screen. */
    @Shadow @Final private Component connectFailedTitle;

    /** Connection by this mod. Null if not started. */
    @Unique private SugConnector sugConnector;

    private ConnectScreenMixin(Component title) {
        super(title);
    }

    /** Starts the connection. */
    @Shadow
    private void connect(
            Minecraft minecraft, ServerAddress address, ServerData server, TransferState transfer) {
        throw new AssertionError();
    }

    /** Changes the displayed status. */
    @Shadow
    private void updateStatus(Component status) {
        throw new AssertionError();
    }

    /** Does the same process again after the destination is decided. */
    @Inject(method = "connect", at = @At("HEAD"), cancellable = true)
    private void connectToSug(
            Minecraft minecraft,
            ServerAddress address,
            ServerData server,
            TransferState transfer,
            CallbackInfo info) {
        if (!HttpModeServers.contains(address, server.ip)) {
            return;
        }
        info.cancel();
        updateStatus(Component.translatable("serverunneedglobalip.connect.checking"));
        sugConnector =
                new SugConnector(
                        AddressProperties.targetOf(address),
                        minecraft,
                        () -> updateStatus(Component.translatable("connect.connecting")),
                        destination ->
                                connect(
                                        minecraft,
                                        AddressProperties.redirect(address, destination),
                                        server,
                                        transfer),
                        this::showFailure);
        sugConnector.start();
    }

    /** Cancels the connection when the screen closes, for example on cancel. */
    @Override
    public void removed() {
        super.removed();
        if (sugConnector != null) {
            sugConnector.cancel();
        }
    }

    /** Shows the same screen as when a vanilla connection fails. */
    @Unique
    private void showFailure(Component reason) {
        ScreenSwitcher.show(minecraft, new DisconnectedScreen(parent, connectFailedTitle, reason));
    }
}
