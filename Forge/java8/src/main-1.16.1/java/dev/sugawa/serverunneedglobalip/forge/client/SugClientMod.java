package dev.sugawa.serverunneedglobalip.forge.client;

import dev.sugawa.serverunneedglobalip.minecraft.client.HttpModeServers;
import dev.sugawa.serverunneedglobalip.minecraft.client.SugClientHolder;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screen.ConnectingScreen;
import net.minecraft.client.gui.screen.DisconnectedScreen;
import net.minecraft.client.gui.screen.MultiplayerScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraftforge.client.event.GuiOpenEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.loading.FMLPaths;

/** Client part of the mod. Changes the screens of Minecraft when they open. */
public final class SugClientMod {
    private SugClientMod() {}

    /** Prepares the client and makes the mod change the screens. */
    public static void register() {
        SugClientHolder.initialize(FMLPaths.CONFIGDIR.get());
        MinecraftForge.EVENT_BUS.register(new SugClientMod());
    }

    /** Runs last, to get the screens that other mods open instead of the vanilla ones. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onScreenOpening(GuiOpenEvent event) {
        if (event.getGui() instanceof MultiplayerScreen) {
            prepareServerList((MultiplayerScreen) event.getGui());
        } else if (event.getGui() instanceof ConnectingScreen
                && !(event.getGui() instanceof RelayConnectingScreen)
                && joinsHttpServer()) {
            event.setGui(new SugConnectingScreen((ConnectingScreen) event.getGui()));
        } else if (event.getGui() instanceof DisconnectedScreen && isPreparing()) {
            event.setCanceled(true);
        }
    }

    /**
     * Makes the server list also show servers exposed over https. Forgets the server of the last
     * attempt to join, because Minecraft keeps it even if another mod then connects to a host
     * without an entry.
     */
    private static void prepareServerList(MultiplayerScreen screen) {
        if (!(screen.oldServerPinger instanceof SugServerPinger)) {
            screen.oldServerPinger = new SugServerPinger(screen.oldServerPinger);
        }
        if (Minecraft.getInstance().world == null) {
            Minecraft.getInstance().setServerData(null);
        }
    }

    /**
     * Returns whether this mod still prepares the destination. Then only the replaced vanilla
     * screen can report a failure, if it failed before it could be stopped.
     */
    private static boolean isPreparing() {
        Screen current = Minecraft.getInstance().currentScreen;
        return current instanceof SugConnectingScreen
                && ((SugConnectingScreen) current).isPreparing();
    }

    /** Returns whether the server list found the server to be exposed over https. */
    private static boolean joinsHttpServer() {
        ServerData server = Minecraft.getInstance().getCurrentServerData();
        return server != null && HttpModeServers.contains(server.serverIP);
    }
}
