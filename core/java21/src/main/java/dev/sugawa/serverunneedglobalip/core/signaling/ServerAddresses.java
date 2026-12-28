package dev.sugawa.serverunneedglobalip.core.signaling;

import java.net.InetSocketAddress;

/**
 * Server addresses used to connect.
 *
 * @param global global address
 * @param lan LAN address
 */
public record ServerAddresses(InetSocketAddress global, InetSocketAddress lan) {}
