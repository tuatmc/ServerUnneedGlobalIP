package dev.sugawa.serverunneedglobalip.minecraft.server;

import dev.sugawa.serverunneedglobalip.core.signaling.ConnectionIdFilter;
import net.minecraft.server.MinecraftServer;

/** 接続のIDの確認. 26.4より前のMinecraftには無い. */
final class AllowedConnectionIds {
    private AllowedConnectionIds() {}

    /** 全ての相手を受け入れる. */
    static ConnectionIdFilter of(MinecraftServer minecraft) {
        return connectionId -> true;
    }
}
