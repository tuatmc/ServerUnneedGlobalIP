package dev.sugawa.serverunneedglobalip.minecraft.client;

import dev.sugawa.serverunneedglobalip.core.client.SugClient;

/** The single {@link SugClient} used by the Minecraft screens. */
public final class SugClientHolder {
    /** Client passed at startup. */
    private static volatile SugClient client;

    private SugClientHolder() {}

    /**
     * Call only once, from the mod entry point. The client is not closed because it is used until
     * Minecraft exits.
     */
    public static void initialize(SugClient sugClient) {
        client = sugClient;
    }

    /** Returns the client that was passed. */
    static SugClient get() {
        return client;
    }
}
