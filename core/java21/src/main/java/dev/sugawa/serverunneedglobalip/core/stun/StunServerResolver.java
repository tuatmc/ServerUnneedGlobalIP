package dev.sugawa.serverunneedglobalip.core.stun;

import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.UnknownHostException;
import java.util.Arrays;

/** Resolver that converts a STUN server in the form "host:port" to an IPv4 address. */
public final class StunServerResolver {
    private StunServerResolver() {}

    /** Resolves the name. Fails if the form is invalid or there is no IPv4 address. */
    public static InetSocketAddress resolve(String server) throws StunConnectionFaildException {
        int separator = server.lastIndexOf(':');
        if (separator <= 0) {
            throw new StunConnectionFaildException("Invalid STUN server address: " + server);
        }
        try {
            int port = Integer.parseInt(server.substring(separator + 1));
            return new InetSocketAddress(resolveIpv4(server.substring(0, separator)), port);
        } catch (IllegalArgumentException e) {
            throw new StunConnectionFaildException("Invalid STUN server address: " + server, e);
        } catch (UnknownHostException e) {
            throw new StunConnectionFaildException(
                    "Could not resolve the STUN server name: " + server, e);
        }
    }

    /** Selects the first IPv4 address. */
    private static InetAddress resolveIpv4(String host) throws UnknownHostException {
        return Arrays.stream(InetAddress.getAllByName(host))
                .filter(Inet4Address.class::isInstance)
                .findFirst()
                .orElseThrow(() -> new UnknownHostException(host));
    }
}
