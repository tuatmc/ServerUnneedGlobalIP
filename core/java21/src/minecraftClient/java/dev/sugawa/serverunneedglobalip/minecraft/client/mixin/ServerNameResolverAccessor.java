package dev.sugawa.serverunneedglobalip.minecraft.client.mixin;

import net.minecraft.client.multiplayer.resolver.AddressCheck;
import net.minecraft.client.multiplayer.resolver.ServerAddressResolver;
import net.minecraft.client.multiplayer.resolver.ServerNameResolver;
import net.minecraft.client.multiplayer.resolver.ServerRedirectHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** The steps with which Minecraft looks up a server. */
@Mixin(ServerNameResolver.class)
public interface ServerNameResolverAccessor {
    /** Returns what looks up a name. */
    @Accessor
    ServerAddressResolver getResolver();

    /** Returns what follows the SRV record. */
    @Accessor
    ServerRedirectHandler getRedirectHandler();

    /** Returns what blocks servers. */
    @Accessor
    AddressCheck getAddressCheck();
}
