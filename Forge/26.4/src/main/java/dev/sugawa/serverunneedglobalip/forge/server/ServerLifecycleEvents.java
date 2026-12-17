package dev.sugawa.serverunneedglobalip.forge.server;

import dev.sugawa.serverunneedglobalip.minecraft.server.SugServerLifecycle;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;

/** サーバの開始と終了のイベント. イベントごとのBUSに登録する. */
final class ServerLifecycleEvents {
    private ServerLifecycleEvents() {}

    /** 開始と終了をlifecycleに伝える. 終了はプレイヤーを切断した後に通知される. */
    static void listen(SugServerLifecycle lifecycle) {
        ServerStartedEvent.BUS.addListener(event -> lifecycle.start(event.getServer()));
        ServerStoppingEvent.BUS.addListener(event -> lifecycle.stopAccepting());
        ServerStoppedEvent.BUS.addListener(event -> lifecycle.stop());
    }
}
