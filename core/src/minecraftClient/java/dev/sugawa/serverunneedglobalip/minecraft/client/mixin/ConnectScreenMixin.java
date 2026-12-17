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

/** サーバ一覧でHTTPモードと分かったサーバなら, バニラの接続の前に接続先を用意する. */
@Mixin(ConnectScreen.class)
abstract class ConnectScreenMixin extends Screen {
    /** 戻り先の画面. */
    @Shadow @Final private Screen parent;

    /** エラー画面の見出し. */
    @Shadow @Final private Component connectFailedTitle;

    /** このModでの接続. 始めていなければnull. */
    @Unique private SugConnector sugConnector;

    private ConnectScreenMixin(Component title) {
        super(title);
    }

    /** 接続を始める. */
    @Shadow
    private void connect(
            Minecraft minecraft, ServerAddress address, ServerData server, TransferState transfer) {
        throw new AssertionError();
    }

    /** 表示する状態を変える. */
    @Shadow
    private void updateStatus(Component status) {
        throw new AssertionError();
    }

    /** 接続先が決まってから, 同じ処理をやり直す. */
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

    /** キャンセルなどで画面が閉じたら接続を中断する. */
    @Override
    public void removed() {
        super.removed();
        if (sugConnector != null) {
            sugConnector.cancel();
        }
    }

    /** バニラの接続の失敗と同じ画面を出す. */
    @Unique
    private void showFailure(Component reason) {
        ScreenSwitcher.show(minecraft, new DisconnectedScreen(parent, connectFailedTitle, reason));
    }
}
