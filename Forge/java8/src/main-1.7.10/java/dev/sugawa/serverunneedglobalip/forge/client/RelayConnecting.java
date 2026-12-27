package dev.sugawa.serverunneedglobalip.forge.client;

import java.net.InetSocketAddress;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.multiplayer.GuiConnecting;

/**
 * Vanilla screen that connects to the destination that this mod decided. Its type shows that it
 * must not be replaced again.
 */
final class RelayConnecting extends GuiConnecting {
    RelayConnecting(GuiScreen parent, Minecraft minecraft, InetSocketAddress destination) {
        super(parent, minecraft, destination.getAddress().getHostAddress(), destination.getPort());
    }
}
