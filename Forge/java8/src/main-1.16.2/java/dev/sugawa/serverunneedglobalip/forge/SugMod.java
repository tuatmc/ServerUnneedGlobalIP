package dev.sugawa.serverunneedglobalip.forge;

import dev.sugawa.serverunneedglobalip.forge.server.SugServerMod;
import dev.sugawa.serverunneedglobalip.minecraft.client.SugClientHolder;
import net.minecraftforge.fml.ExtensionPoint;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.loading.FMLEnvironment;
import net.minecraftforge.fml.loading.FMLPaths;
import net.minecraftforge.fml.network.FMLNetworkConstants;
import org.apache.commons.lang3.tuple.Pair;

/**
 * Mod entry point. Forge allows only one entry point, so this splits into the dedicated server and
 * the client.
 */
@Mod("serverunneedglobalip")
public final class SugMod {
    /** Prepares the server part on a dedicated server and the client part on a client. */
    public SugMod() {
        allowMissingOnOtherSide();
        if (FMLEnvironment.dist.isDedicatedServer()) {
            SugServerMod.register();
        } else {
            SugClientHolder.initialize(FMLPaths.CONFIGDIR.get());
        }
    }

    /**
     * The mod is not required on the server or on the client. Forge for these versions does not
     * read this from mods.toml.
     */
    private static void allowMissingOnOtherSide() {
        ModLoadingContext.get()
                .registerExtensionPoint(
                        ExtensionPoint.DISPLAYTEST,
                        () ->
                                Pair.of(
                                        () -> FMLNetworkConstants.IGNORESERVERONLY,
                                        (version, fromServer) -> true));
    }
}
