package dev.sugawa.serverunneedglobalip.minecraft.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;

/** 画面の切り替え. 呼び方がMinecraftのバージョンで違う. */
public final class ScreenSwitcher {
    private ScreenSwitcher() {}

    /** 画面を切り替える. 描画スレッドから呼ぶ. */
    public static void show(Minecraft minecraft, Screen screen) {
        minecraft.gui.setScreen(screen);
    }
}
