package dev.sugawa.serverunneedglobalip.forge.server;

import dev.sugawa.serverunneedglobalip.core.config.ConfigType;
import dev.sugawa.serverunneedglobalip.forge.ForgeConfigProvider;
import dev.sugawa.serverunneedglobalip.minecraft.server.SugServerLifecycle;

/** 専用サーバの処理. */
public final class SugServerMod {
    private SugServerMod() {}

    /** Minecraftの開始と終了に合わせて動くようにする. */
    public static void register() {
        ServerLifecycleEvents.listen(
                new SugServerLifecycle(
                        () -> ForgeConfigProvider.load(ConfigType.COMMON, ConfigType.SERVER)));
    }
}
