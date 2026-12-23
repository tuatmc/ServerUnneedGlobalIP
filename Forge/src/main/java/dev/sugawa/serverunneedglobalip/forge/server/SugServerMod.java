package dev.sugawa.serverunneedglobalip.forge.server;

import dev.sugawa.serverunneedglobalip.core.config.ConfigType;
import dev.sugawa.serverunneedglobalip.forge.ForgeConfigProvider;
import dev.sugawa.serverunneedglobalip.minecraft.server.SugServerLifecycle;
import net.minecraftforge.fml.loading.FMLPaths;

/** Dedicated server part of the mod. */
public final class SugServerMod {
    private SugServerMod() {}

    /** Makes the mod run along with the start and stop of Minecraft. */
    public static void register() {
        ServerLifecycleEvents.listen(
                new SugServerLifecycle(
                        () -> ForgeConfigProvider.load(ConfigType.COMMON, ConfigType.SERVER),
                        FMLPaths.GAMEDIR.get()));
    }
}
