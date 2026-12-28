package dev.sugawa.serverunneedglobalip.forge.client;

import java.net.InetSocketAddress;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.multiplayer.GuiConnecting;
import net.minecraft.util.text.TextComponentString;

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
            networkManager.closeChannel(new TextComponentString("Aborted"));
            mc.displayGuiScreen(previousGuiScreen);
        } else {
            super.updateScreen();
        }
    }
}
