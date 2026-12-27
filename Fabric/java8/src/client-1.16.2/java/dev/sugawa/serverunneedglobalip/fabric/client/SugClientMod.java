package dev.sugawa.serverunneedglobalip.fabric.client;

import dev.sugawa.serverunneedglobalip.minecraft.client.SugClientHolder;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.loader.api.FabricLoader;

/** Mod entry point loaded only on the client. */
public final class SugClientMod implements ClientModInitializer {
    /** Reads the config and makes it possible to connect to servers that have this mod. */
    @Override
    public void onInitializeClient() {
        SugClientHolder.initialize(FabricLoader.getInstance().getConfigDir());
    }
}
