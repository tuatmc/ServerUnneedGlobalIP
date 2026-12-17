package dev.sugawa.serverunneedglobalip.minecraft.server;

import dev.sugawa.serverunneedglobalip.core.signaling.ConnectionIdFilter;
import java.util.Optional;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.dedicated.DedicatedServer;
import net.minecraft.server.dedicated.DedicatedServerProperties;

/** 接続のIDの確認. 26.4から, server.propertiesのallowed-connection-idsで設定できる. */
final class AllowedConnectionIds {
    private AllowedConnectionIds() {}

    /** 通常の接続と同じ基準で確かめる. */
    static ConnectionIdFilter of(MinecraftServer minecraft) {
        DedicatedServer server = (DedicatedServer) minecraft;
        return connectionId -> accepts(server.getProperties(), connectionId);
    }

    /** 設定が空なら, 全ての相手を受け入れる. */
    private static boolean accepts(
            DedicatedServerProperties properties, Optional<String> connectionId) {
        return properties.allowedConnectionIds.isEmpty()
                || properties.acceptsConnectionId(connectionId.orElse(null));
    }
}
