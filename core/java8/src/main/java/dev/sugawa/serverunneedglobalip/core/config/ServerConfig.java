package dev.sugawa.serverunneedglobalip.core.config;

import java.time.Duration;

/** Settings for the server only. */
public final class ServerConfig {
    /** LAN IP address of the server. Unspecified if empty. */
    private final String serverIp;

    /** Interval at which the server info is refreshed. */
    private final Duration serverinfoInterval;

    /** UDP port used for UDP hole punching. */
    private final int sugPort;

    /** TCP port to listen on for HTTP. */
    private final int httpPort;

    /** Signaling method. */
    private final SignalingMode mode;

    /** Settings used only in SRV_US mode. */
    private final SrvUsConfig srvUs;

    public ServerConfig(
            String serverIp,
            Duration serverinfoInterval,
            int sugPort,
            int httpPort,
            SignalingMode mode,
            SrvUsConfig srvUs) {
        this.serverIp = serverIp;
        this.serverinfoInterval = serverinfoInterval;
        this.sugPort = sugPort;
        this.httpPort = httpPort;
        this.mode = mode;
        this.srvUs = srvUs;
    }

    /** Returns the LAN IP address of the server. Unspecified if empty. */
    public String serverIp() {
        return serverIp;
    }

    /** Returns the interval at which the server info is refreshed. */
    public Duration serverinfoInterval() {
        return serverinfoInterval;
    }

    /** Returns the UDP port used for UDP hole punching. */
    public int sugPort() {
        return sugPort;
    }

    /** Returns the TCP port to listen on for HTTP. */
    public int httpPort() {
        return httpPort;
    }

    /** Returns the signaling method. */
    public SignalingMode mode() {
        return mode;
    }

    /** Returns the settings used only in SRV_US mode. */
    public SrvUsConfig srvUs() {
        return srvUs;
    }
}
