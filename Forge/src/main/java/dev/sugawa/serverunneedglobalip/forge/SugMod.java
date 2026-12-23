package dev.sugawa.serverunneedglobalip.forge;

import dev.sugawa.serverunneedglobalip.forge.client.SugClientMod;
import dev.sugawa.serverunneedglobalip.forge.server.SugServerMod;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.loading.FMLEnvironment;

/**
 * Mod entry point. Forge allows only one entry point, so this splits into the dedicated server and
 * the client.
 */
@Mod(SugMod.MOD_ID)
public final class SugMod {
    /** ModID. */
    public static final String MOD_ID = "serverunneedglobalip";

    /**
     * Prepares the server part on a dedicated server and the client part on a client. The classes
     * of the other side are not loaded.
     */
    public SugMod() {
        if (FMLEnvironment.dist.isDedicatedServer()) {
            SugServerMod.register();
        } else {
            SugClientMod.initialize();
        }
    }
}
