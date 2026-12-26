package dev.sugawa.serverunneedglobalip.neoforge;

import dev.sugawa.serverunneedglobalip.neoforge.client.SugClientMod;
import dev.sugawa.serverunneedglobalip.neoforge.server.SugServerMod;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.Mod;

/**
 * Mod entry point. Early NeoForge has no entry point for one side only, so this splits into the
 * dedicated server and the client.
 */
@Mod(SugMod.MOD_ID)
public final class SugMod {
    /** ModID. */
    public static final String MOD_ID = "serverunneedglobalip";

    /**
     * Prepares the server part on a dedicated server and the client part on a client. The classes
     * of the other side are not loaded.
     */
    public SugMod(Dist dist) {
        if (dist.isDedicatedServer()) {
            SugServerMod.register();
        } else {
            SugClientMod.initialize();
        }
    }
}
