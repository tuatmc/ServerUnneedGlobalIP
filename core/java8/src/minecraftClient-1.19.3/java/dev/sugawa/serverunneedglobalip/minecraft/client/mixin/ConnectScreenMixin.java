package dev.sugawa.serverunneedglobalip.minecraft.client.mixin;

import dev.sugawa.serverunneedglobalip.core.client.TargetServer;
import dev.sugawa.serverunneedglobalip.minecraft.client.HttpModeServers;
import dev.sugawa.serverunneedglobalip.minecraft.client.Message;
import dev.sugawa.serverunneedglobalip.minecraft.client.SugConnector;
import dev.sugawa.serverunneedglobalip.minecraft.client.Texts;
import java.net.InetSocketAddress;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.DisconnectedScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.network.chat.CommonComponents;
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
 * exposed over https. The parameters differ between Minecraft versions.
 */
@Mixin(ConnectScreen.class)
abstract class ConnectScreenMixin extends Screen {
    /** Screen to return to. */
    @Shadow @Final private Screen parent;

    /** Connection by this mod. Null if not started. */
    @Unique private SugConnector sugConnector;

    private ConnectScreenMixin(Component title) {
        super(title);
    }

    /** Starts the connection. */
    @Shadow
    private void connect(Minecraft minecraft, ServerAddress address, ServerData server) {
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
            Minecraft minecraft, ServerAddress address, ServerData server, CallbackInfo info) {
        if (server == null || !HttpModeServers.contains(address.getHost(), server.ip)) {
            return;
        }
        info.cancel();
        updateStatus(Texts.translate("serverunneedglobalip.connect.checking"));
        sugConnector =
                new SugConnector(
                        new TargetServer(address.getHost(), Optional.empty()),
                        minecraft,
                        () -> updateStatus(Texts.translate("connect.connecting")),
                        destination -> connect(minecraft, addressOf(destination), server),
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

    /** Returns the destination in the form of Minecraft. */
    @Unique
    private static ServerAddress addressOf(InetSocketAddress destination) {
        return new ServerAddress(destination.getAddress().getHostAddress(), destination.getPort());
    }

    /** Shows the same screen as when a vanilla connection fails. */
    @Unique
    private void showFailure(Message reason) {
        minecraft.setScreen(
                new DisconnectedScreen(parent, CommonComponents.CONNECT_FAILED, Texts.of(reason)));
    }
}
