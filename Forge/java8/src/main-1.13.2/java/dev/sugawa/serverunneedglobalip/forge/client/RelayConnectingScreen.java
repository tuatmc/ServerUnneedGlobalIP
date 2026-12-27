package dev.sugawa.serverunneedglobalip.forge.client;

import java.net.InetSocketAddress;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiConnecting;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.resources.I18n;
import net.minecraft.util.text.TextComponentTranslation;

/** Vanilla connecting screen for a decided destination. The type tells it apart from the others. */
final class RelayConnectingScreen extends GuiConnecting {
    /** Whether the player cancelled. */
    private boolean cancelled;

    RelayConnectingScreen(GuiScreen parent, Minecraft minecraft, InetSocketAddress destination) {
        super(parent, minecraft, destination.getAddress().getHostAddress(), destination.getPort());
    }

    /** Adds the same button. It remembers the cancel, and does it at once if possible. */
    @Override
    protected void initGui() {
        addButton(
                new GuiButton(0, width / 2 - 100, height / 4 + 132, I18n.format("gui.cancel")) {
                    @Override
                    public void onClick(double mouseX, double mouseY) {
                        cancelled = true;
                        tick();
                    }
                });
    }

    /**
     * Leaves only when the connection is open. The cancel of Minecraft crashes if it is clicked
     * just before that.
     */
    @Override
    public void tick() {
        if (cancelled && networkManager != null && networkManager.isChannelOpen()) {
            cancel = true;
            networkManager.closeChannel(new TextComponentTranslation("connect.aborted"));
            mc.displayGuiScreen(previousGuiScreen);
        } else {
            super.tick();
        }
    }
}
