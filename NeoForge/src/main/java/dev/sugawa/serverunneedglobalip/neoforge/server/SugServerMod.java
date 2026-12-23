package dev.sugawa.serverunneedglobalip.neoforge.server;

import dev.sugawa.serverunneedglobalip.core.config.ConfigType;
import dev.sugawa.serverunneedglobalip.minecraft.server.SugServerLifecycle;
import dev.sugawa.serverunneedglobalip.neoforge.NeoForgeConfigProvider;
import dev.sugawa.serverunneedglobalip.neoforge.SugMod;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;

/** Mod entry point loaded only on the dedicated server. */
@Mod(value = SugMod.MOD_ID, dist = Dist.DEDICATED_SERVER)
public final class SugServerMod {
    /**
     * Makes the mod run along with the start and stop of Minecraft. The stop event comes after the
     * players are disconnected.
     */
    public SugServerMod(ModContainer container) {
        SugServerLifecycle lifecycle =
                new SugServerLifecycle(
                        () ->
                                NeoForgeConfigProvider.load(
                                        container, ConfigType.COMMON, ConfigType.SERVER),
                        FMLPaths.GAMEDIR.get());

        IEventBus events = NeoForge.EVENT_BUS;
        events.addListener(ServerStartedEvent.class, event -> lifecycle.start(event.getServer()));
        events.addListener(ServerStoppingEvent.class, event -> lifecycle.stopAccepting());
        events.addListener(ServerStoppedEvent.class, event -> lifecycle.stop());
    }
}
