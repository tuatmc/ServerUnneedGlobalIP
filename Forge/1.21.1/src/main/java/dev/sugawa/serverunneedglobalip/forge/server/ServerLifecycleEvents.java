package dev.sugawa.serverunneedglobalip.forge.server;

import dev.sugawa.serverunneedglobalip.minecraft.server.SugServerLifecycle;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.EventPriority;

/** サーバの開始と終了のイベント. 1.21.1のForgeは共通のEVENT_BUSに登録する. */
final class ServerLifecycleEvents {
    private ServerLifecycleEvents() {}

    /** 開始と終了をlifecycleに伝える. 終了はプレイヤーを切断した後に通知される. */
    static void listen(SugServerLifecycle lifecycle) {
        MinecraftForge.EVENT_BUS.addListener(
                EventPriority.NORMAL,
                false,
                ServerStartedEvent.class,
                event -> lifecycle.start(event.getServer()));
        MinecraftForge.EVENT_BUS.addListener(
                EventPriority.NORMAL,
                false,
                ServerStoppingEvent.class,
                event -> lifecycle.stopAccepting());
        MinecraftForge.EVENT_BUS.addListener(
                EventPriority.NORMAL, false, ServerStoppedEvent.class, event -> lifecycle.stop());
    }
}
