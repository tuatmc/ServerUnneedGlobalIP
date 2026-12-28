package dev.sugawa.serverunneedglobalip.core.signaling;

import java.util.Optional;

/**
 * Server info used for the server list display and for connecting.
 *
 * @param addresses addresses of the server
 * @param status JSON that Minecraft returns for a normal status ping, or empty if the server does
 *     not return it
 */
public record ServerInfo(ServerAddresses addresses, Optional<String> status) {}
