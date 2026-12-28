package dev.sugawa.serverunneedglobalip.forge.client;

import java.net.InetSocketAddress;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screen.ConnectingScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.button.Button;
import net.minecraft.util.text.TranslationTextComponent;

/** Vanilla connecting screen for a decided destination. The type tells it apart from the others. */
final class RelayConnectingScreen extends ConnectingScreen {
    /** Whether the player cancelled. */
    private boolean cancelled;

    RelayConnectingScreen(Screen parent, Minecraft minecraft, InetSocketAddress destination) {
        super(parent, minecraft, destination.getAddress().getHostAddress(), destination.getPort());
    }

    /** Adds the same button. It remembers the cancel, and does it at once if possible. */
    @Override
    protected void init() {
        addButton(
                new Button(
                        width / 2 - 100,
                        height / 4 + 132,
                        200,
                        20,
                        new TranslationTextComponent("gui.cancel"),
                        button -> {
                            cancelled = true;
                            tick();
                        }));
    }

    /**
     * Leaves only when the connection is open. The cancel of Minecraft crashes if it is clicked
     * just before that.
     */
    @Override
    public void tick() {
        if (cancelled && networkManager != null && networkManager.isChannelOpen()) {
            cancel = true;
            networkManager.closeChannel(new TranslationTextComponent("connect.aborted"));
            minecraft.displayGuiScreen(previousGuiScreen);
        } else {
            super.tick();
        }
    }
}
