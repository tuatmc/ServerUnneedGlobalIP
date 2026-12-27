package dev.sugawa.serverunneedglobalip.forge.client;

import java.net.InetSocketAddress;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiConnecting;
import net.minecraft.client.gui.GuiScreen;

/** Vanilla connecting screen for a decided destination. The type tells it apart from the others. */
final class RelayConnectingScreen extends GuiConnecting {
    RelayConnectingScreen(GuiScreen parent, Minecraft minecraft, InetSocketAddress destination) {
        super(parent, minecraft, destination.getAddress().getHostAddress(), destination.getPort());
    }
}
