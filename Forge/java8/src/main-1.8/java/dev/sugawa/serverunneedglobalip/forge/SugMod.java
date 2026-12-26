package dev.sugawa.serverunneedglobalip.forge;

import dev.sugawa.serverunneedglobalip.forge.client.SugClientMod;
import dev.sugawa.serverunneedglobalip.forge.server.SugServerMod;
import java.nio.file.Path;
import net.minecraftforge.fml.common.FMLCommonHandler;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;
import net.minecraftforge.fml.common.event.FMLServerStartedEvent;
import net.minecraftforge.fml.common.event.FMLServerStoppedEvent;
import net.minecraftforge.fml.common.event.FMLServerStoppingEvent;

/**
 * Mod entry point. Splits into the dedicated server and the client. The mod is not required on the
 * other side.
 */
@Mod(
        modid = "serverunneedglobalip",
        name = "ServerUnneedGlobalIP",
        version = Declaration.VERSION,
        acceptedMinecraftVersions = Declaration.MINECRAFT_RANGE,
        dependencies = "required-after:Forge@" + Declaration.FORGE_RANGE,
        acceptableRemoteVersions = "*")
public final class SugMod {
    /** Server part. Null on a client, also while it runs a singleplayer world. */
    private SugServerMod server;

    /** Prepares the server part on a dedicated server and the client part on a client. */
    @Mod.EventHandler
    public void prepare(FMLPreInitializationEvent event) {
        Path configDirectory = event.getModConfigurationDirectory().toPath();
        if (event.getSide().isServer()) {
            server = new SugServerMod(configDirectory);
        } else {
            SugClientMod.register(configDirectory);
        }
    }

    /** Starts after Minecraft listens. */
    @Mod.EventHandler
    public void onStarted(FMLServerStartedEvent event) {
        if (server != null) {
            server.start(FMLCommonHandler.instance().getMinecraftServerInstance());
        }
    }

    /** Refuses new players. */
    @Mod.EventHandler
    public void onStopping(FMLServerStoppingEvent event) {
        if (server != null) {
            server.stopAccepting();
        }
    }

    /** Stops after the players are disconnected. */
    @Mod.EventHandler
    public void onStopped(FMLServerStoppedEvent event) {
        if (server != null) {
            server.stop();
        }
    }
}
