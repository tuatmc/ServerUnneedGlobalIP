package dev.sugawa.serverunneedglobalip.minecraft.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;

/** Switches screens. The way to call it differs between Minecraft versions. */
public final class ScreenSwitcher {
    private ScreenSwitcher() {}

    /** Switches the screen. Call from the render thread. */
    public static void show(Minecraft minecraft, Screen screen) {
        minecraft.gui.setScreen(screen);
    }
}
