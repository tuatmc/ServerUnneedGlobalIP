package dev.sugawa.serverunneedglobalip.forge.client.mixin;

import dev.sugawa.serverunneedglobalip.core.client.TargetServer;
import dev.sugawa.serverunneedglobalip.forge.client.Texts;
import dev.sugawa.serverunneedglobalip.minecraft.client.HttpModeServers;
import dev.sugawa.serverunneedglobalip.minecraft.client.Message;
import dev.sugawa.serverunneedglobalip.minecraft.client.SugConnector;
import java.net.InetSocketAddress;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.DialogTexts;
import net.minecraft.client.gui.screen.ConnectingScreen;
import net.minecraft.client.gui.screen.DisconnectedScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.util.text.ITextComponent;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Prepares the destination before the vanilla connection if the server list found the server to be
 * exposed over https.
 */
@Mixin(ConnectingScreen.class)
abstract class ConnectingScreenMixin extends Screen {
    /** Screen to return to. */
    @Shadow @Final private Screen parent;

    /** Entry used to join. Null if another mod connects by host and port. */
    @Unique private ServerData sugEntry;

    /** Connection by this mod. Null if not started. */
    @Unique private SugConnector sugConnector;

    private ConnectingScreenMixin(ITextComponent title) {
        super(title);
    }

    /** Starts the connection. */
    @Shadow
    private void connect(String host, int port) {
        throw new AssertionError();
    }

    /** Changes the displayed status. */
    @Shadow
    private void updateStatus(ITextComponent status) {
        throw new AssertionError();
    }

    /**
     * Remembers the entry. {@link Minecraft#getCurrentServer} may still have the one of an earlier
     * attempt.
     */
    @ModifyArg(
            method =
                    "<init>(Lnet/minecraft/client/gui/screen/Screen;Lnet/minecraft/client/Minecraft;Lnet/minecraft/client/multiplayer/ServerData;)V",
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lnet/minecraft/client/Minecraft;setCurrentServer(Lnet/minecraft/client/multiplayer/ServerData;)V"))
    private ServerData rememberEntry(ServerData entry) {
        sugEntry = entry;
        return entry;
    }

    /**
     * Does the same process again after the destination is decided. The host can differ from the
     * entry, because Minecraft before 1.17 has already followed its SRV record.
     */
    @Inject(method = "connect", at = @At("HEAD"), cancellable = true)
    private void connectToSug(String host, int port, CallbackInfo info) {
        if (sugConnector != null || sugEntry == null || !HttpModeServers.contains(sugEntry.ip)) {
            return;
        }
        info.cancel();
        updateStatus(Texts.translate("serverunneedglobalip.connect.checking"));
        sugConnector =
                new SugConnector(
                        new TargetServer(sugEntry.ip, Optional.empty()),
                        minecraft,
                        () -> updateStatus(Texts.translate("connect.connecting")),
                        this::connectTo,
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

    /** Continues with the vanilla connection to the relay. */
    @Unique
    private void connectTo(InetSocketAddress destination) {
        connect(destination.getAddress().getHostAddress(), destination.getPort());
    }

    /** Shows the same screen as when a vanilla connection fails. */
    @Unique
    private void showFailure(Message reason) {
        minecraft.setScreen(
                new DisconnectedScreen(parent, DialogTexts.CONNECT_FAILED, Texts.of(reason)));
    }
}
