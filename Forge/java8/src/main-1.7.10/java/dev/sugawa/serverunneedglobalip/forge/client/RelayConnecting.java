package dev.sugawa.serverunneedglobalip.forge.client;

import cpw.mods.fml.client.FMLClientHandler;
import java.net.InetSocketAddress;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.multiplayer.GuiConnecting;
import net.minecraft.client.network.NetHandlerLoginClient;
import net.minecraft.client.network.NetHandlerPlayClient;
import net.minecraft.util.ChatComponentText;

/**
 * Vanilla screen that connects to the destination that this mod decided. Its type shows that it
 * must not be replaced again.
 */
final class RelayConnecting extends GuiConnecting {
    /** Whether the player cancelled. */
    private boolean cancelled;

    RelayConnecting(GuiScreen parent, Minecraft minecraft, InetSocketAddress destination) {
        super(parent, minecraft, destination.getAddress().getHostAddress(), destination.getPort());
    }

    /** Remembers the cancel, and does it at once if possible. */
    @Override
    protected void actionPerformed(GuiButton button) {
        if (button.id == 0) {
            cancelled = true;
            updateScreen();
        }
    }

    /**
     * Leaves only when the connection is open. The cancel of Minecraft crashes if it is clicked
     * just before that.
     */
    @Override
    public void updateScreen() {
        if (cancelled && networkManager != null && networkManager.isChannelOpen()) {
            cancel = true;
            finishLogin();
            networkManager.closeChannel(new ChatComponentText("Aborted"));
            mc.displayGuiScreen(previousGuiScreen);
        } else {
            super.updateScreen();
        }
    }

    /**
     * Switches to the handler of the game, as Minecraft does after the login. From the login on,
     * Forge cannot close the connection without it.
     */
    private void finishLogin() {
        if (networkManager.getNetHandler() instanceof NetHandlerLoginClient) {
            NetHandlerPlayClient handler =
                    new NetHandlerPlayClient(mc, previousGuiScreen, networkManager);
            networkManager.setNetHandler(handler);
            FMLClientHandler.instance().setPlayClient(handler);
        }
    }
}
