package dev.sugawa.serverunneedglobalip.minecraft.client;

import dev.sugawa.serverunneedglobalip.minecraft.client.mixin.ServerNameResolverAccessor;
import java.util.Optional;
import net.minecraft.client.multiplayer.resolver.ResolvedServerAddress;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.client.multiplayer.resolver.ServerNameResolver;

/** SRV record of a server. */
final class SrvRecord {
    private SrvRecord() {}

    /**
     * Returns whether the host exists, but its record leads to a name that does not. False if
     * Minecraft blocks the host.
     */
    static boolean leadsToUnknownName(ServerAddress server) {
        ServerNameResolverAccessor lookup = (ServerNameResolverAccessor) ServerNameResolver.DEFAULT;
        return isAllowedHost(lookup, server)
                && lookup.getRedirectHandler()
                        .lookupRedirect(server)
                        .filter(target -> !lookup.getResolver().resolve(target).isPresent())
                        .isPresent();
    }

    /** Returns whether the host exists and is not blocked. */
    private static boolean isAllowedHost(ServerNameResolverAccessor lookup, ServerAddress server) {
        Optional<ResolvedServerAddress> host = lookup.getResolver().resolve(server);
        return host.isPresent()
                && lookup.getAddressCheck().isAllowed(server)
                && lookup.getAddressCheck().isAllowed(host.get());
    }
}
