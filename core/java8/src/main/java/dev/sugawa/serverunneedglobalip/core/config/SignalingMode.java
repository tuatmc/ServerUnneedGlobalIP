package dev.sugawa.serverunneedglobalip.core.config;

/** How the server and the client exchange addresses. */
public enum SignalingMode {
    /** Listens for HTTP on localhost and exposes it through srv.us. */
    SRV_US,
    /** Listens for HTTP on localhost and exposes it through a tunnel that the user provides. */
    HTTP
}
