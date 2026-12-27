package dev.sugawa.serverunneedglobalip.forge.client;

import cpw.mods.fml.common.eventhandler.EventPriority;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import dev.sugawa.serverunneedglobalip.minecraft.client.HttpModeServers;
import dev.sugawa.serverunneedglobalip.minecraft.client.SugClientHolder;
import java.nio.file.Path;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiDisconnected;
import net.minecraft.client.gui.GuiMultiplayer;
import net.minecraft.client.multiplayer.GuiConnecting;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraftforge.client.event.GuiOpenEvent;
import net.minecraftforge.common.MinecraftForge;

/** Client part of the mod. Changes the screens of Minecraft when they open. */
public final class SugClientMod {
    /** Screen that was opened last, if it is the one of this mod. Otherwise null. */
    private volatile SugConnecting connecting;

    private SugClientMod() {}

    /** Reads the config and starts to watch the screens. */
    public static void register(Path configDirectory) {
        SugClientHolder.initialize(configDirectory);
        MinecraftForge.EVENT_BUS.register(new SugClientMod());
    }

    /** Runs last, to get the screens that other mods open instead of the vanilla ones. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onOpen(GuiOpenEvent event) {
        if (event.gui instanceof GuiDisconnected) {
            event.setCanceled(isFromReplacedScreen());
            return;
        }
        connecting = null;
        if (event.gui instanceof GuiMultiplayer) {
            prepareServerList((GuiMultiplayer) event.gui);
        } else if (event.gui instanceof GuiConnecting && leadsToHttpServer(event.gui)) {
            connecting = SugConnecting.insteadOf((GuiConnecting) event.gui);
            event.gui = connecting;
        }
    }

    /**
     * Returns whether a failure comes from the vanilla screen that this mod replaced. Its thread
     * may have failed just before it was stopped.
     */
    private boolean isFromReplacedScreen() {
        SugConnecting current = connecting;
        return current != null && current.isPreparing();
    }

    /** Makes the status ping of the screen find servers exposed over https. */
    private static void prepareServerList(GuiMultiplayer screen) {
        if (!(screen.oldServerPinger instanceof SugServerPinger)) {
            screen.oldServerPinger = new SugServerPinger(screen.oldServerPinger);
        }
        forgetLastServer();
    }

    /**
     * Forgets the entry that was joined last. Otherwise, a mod that later connects to a host
     * without an entry would be led to that server. While playing, Minecraft still needs it.
     */
    private static void forgetLastServer() {
        Minecraft minecraft = Minecraft.getMinecraft();
        if (minecraft.theWorld == null) {
            minecraft.setServerData(null);
        }
    }

    /** Returns whether a server exposed over https is joined, and not yet through the relay. */
    private static boolean leadsToHttpServer(Object screen) {
        ServerData server = Minecraft.getMinecraft().getCurrentServerData();
        return !(screen instanceof RelayConnecting)
                && server != null
                && HttpModeServers.contains(server.serverIP);
    }
}
