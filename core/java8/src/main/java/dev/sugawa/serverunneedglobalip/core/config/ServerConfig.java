package dev.sugawa.serverunneedglobalip.core.config;

import java.time.Duration;

/**
 * Settings for the server only.
 *
 * @param serverIp LAN IP address of the server. Unspecified if empty
 * @param serverinfoInterval interval at which the server info is refreshed
 * @param sugPort UDP port used for UDP hole punching
 * @param httpPort TCP port to listen on for HTTP
 * @param mode signaling method
 * @param srvUs settings used only in SRV_US mode
 */
public record ServerConfig(
        String serverIp,
        Duration serverinfoInterval,
        int sugPort,
        int httpPort,
        SignalingMode mode,
        SrvUsConfig srvUs) {}
