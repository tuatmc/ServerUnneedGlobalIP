package dev.sugawa.serverunneedglobalip.forge.server;

import dev.sugawa.serverunneedglobalip.core.config.ConfigType;
import dev.sugawa.serverunneedglobalip.forge.ForgeConfigProvider;
import dev.sugawa.serverunneedglobalip.minecraft.server.SugServerLifecycle;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;

/** 専用サーバの処理. */
public final class SugServerMod {
    private SugServerMod() {}

    /** Minecraftの開始と終了に合わせて動くようにする. 終了はプレイヤーを切断した後に通知される. */
    public static void register() {
        SugServerLifecycle lifecycle =
                new SugServerLifecycle(
                        () -> ForgeConfigProvider.load(ConfigType.COMMON, ConfigType.SERVER));

        ServerStartedEvent.BUS.addListener(event -> lifecycle.start(event.getServer()));
        ServerStoppingEvent.BUS.addListener(event -> lifecycle.stopAccepting());
        ServerStoppedEvent.BUS.addListener(event -> lifecycle.stop());
    }
}
