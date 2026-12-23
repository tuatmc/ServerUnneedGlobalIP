package dev.sugawa.serverunneedglobalip.core.client;

import dev.sugawa.serverunneedglobalip.core.signaling.ServerInfo;
import java.util.Optional;

/**
 * What the server list shows.
 *
 * @param info server info
 * @param natFailure reason why the NAT check failed, or empty if it succeeded
 */
public record ListedServer(ServerInfo info, Optional<Exception> natFailure) {}
