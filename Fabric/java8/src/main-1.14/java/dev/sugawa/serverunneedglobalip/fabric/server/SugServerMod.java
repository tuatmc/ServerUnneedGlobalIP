package dev.sugawa.serverunneedglobalip.fabric.server;

import dev.sugawa.serverunneedglobalip.minecraft.server.SugServerLifecycle;
import net.fabricmc.api.DedicatedServerModInitializer;
import net.fabricmc.loader.api.FabricLoader;

/** Mod entry point loaded only on the dedicated server. */
public final class SugServerMod implements DedicatedServerModInitializer {
    /** Runs the mod. Held statically because a mixin of Minecraft uses it. */
    private static SugServerLifecycle lifecycle;

    /** Prepares the mod. A mixin makes it run along with the start and stop of Minecraft. */
    @Override
    public void onInitializeServer() {
        FabricLoader loader = FabricLoader.getInstance();
        lifecycle = new SugServerLifecycle(loader.getConfigDir(), loader.getGameDir());
    }

    /** Returns what to call when Minecraft starts and stops. */
    public static SugServerLifecycle lifecycle() {
        return lifecycle;
    }
}
