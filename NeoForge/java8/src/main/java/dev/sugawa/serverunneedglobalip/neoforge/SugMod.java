package dev.sugawa.serverunneedglobalip.neoforge;

import dev.sugawa.serverunneedglobalip.minecraft.client.SugClientHolder;
import dev.sugawa.serverunneedglobalip.neoforge.server.SugServerMod;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.fml.loading.FMLPaths;

/**
 * Mod entry point. NeoForge before 1.20.5 has no entry points for one side, so this splits into the
 * dedicated server and the client.
 */
@Mod("serverunneedglobalip")
public final class SugMod {
    /** Prepares the server part on a dedicated server and the client part on a client. */
    public SugMod() {
        if (FMLEnvironment.dist.isDedicatedServer()) {
            SugServerMod.register();
        } else {
            SugClientHolder.initialize(FMLPaths.CONFIGDIR.get());
        }
    }
}
