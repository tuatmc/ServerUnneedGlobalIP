package dev.sugawa.serverunneedglobalip.minecraft.server;

import dev.sugawa.serverunneedglobalip.core.signaling.ConnectionIdFilter;
import java.util.Optional;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.dedicated.DedicatedServer;
import net.minecraft.server.dedicated.DedicatedServerProperties;

/**
 * Connection ID check. Since 26.4, it can be set with allowed-connection-ids in server.properties.
 */
final class AllowedConnectionIds {
    private AllowedConnectionIds() {}

    /** Checks by the same rule as a normal connection. */
    static ConnectionIdFilter of(MinecraftServer minecraft) {
        DedicatedServer server = (DedicatedServer) minecraft;
        return connectionId -> accepts(server.getProperties(), connectionId);
    }

    /** Accepts all peers if the setting is empty. */
    private static boolean accepts(
            DedicatedServerProperties properties, Optional<String> connectionId) {
        return properties.allowedConnectionIds.isEmpty()
                || properties.acceptsConnectionId(connectionId.orElse(null));
    }
}
