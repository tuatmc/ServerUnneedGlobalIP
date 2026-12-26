package dev.sugawa.serverunneedglobalip.minecraft.server;

import dev.sugawa.serverunneedglobalip.core.signaling.ConnectionIdFilter;
import net.minecraft.server.MinecraftServer;

/** Connection ID check. Does not exist in Minecraft before 26.4. */
final class AllowedConnectionIds {
    private AllowedConnectionIds() {}

    /** Accepts all peers. */
    static ConnectionIdFilter of(MinecraftServer minecraft) {
        return connectionId -> true;
    }
}
