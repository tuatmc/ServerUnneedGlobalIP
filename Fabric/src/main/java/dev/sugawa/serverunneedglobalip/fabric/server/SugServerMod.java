package dev.sugawa.serverunneedglobalip.fabric.server;

import dev.sugawa.serverunneedglobalip.core.config.ConfigType;
import dev.sugawa.serverunneedglobalip.fabric.FabricConfigLoader;
import dev.sugawa.serverunneedglobalip.minecraft.server.SugServerLifecycle;
import net.fabricmc.api.DedicatedServerModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.loader.api.FabricLoader;

/** 専用サーバだけで読み込まれるModの入口. */
public final class SugServerMod implements DedicatedServerModInitializer {
    /** Minecraftの開始と終了に合わせて動くようにする. 終了はプレイヤーを切断した後に通知される. */
    @Override
    public void onInitializeServer() {
        SugServerLifecycle lifecycle =
                new SugServerLifecycle(
                        () -> FabricConfigLoader.load(ConfigType.COMMON, ConfigType.SERVER),
                        FabricLoader.getInstance().getGameDir());
        ServerLifecycleEvents.SERVER_STARTED.register(lifecycle::start);
        ServerLifecycleEvents.SERVER_STOPPING.register(minecraft -> lifecycle.stopAccepting());
        ServerLifecycleEvents.SERVER_STOPPED.register(minecraft -> lifecycle.stop());
    }
}
