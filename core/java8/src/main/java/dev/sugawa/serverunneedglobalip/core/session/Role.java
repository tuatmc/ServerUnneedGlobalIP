package dev.sugawa.serverunneedglobalip.core.session;

/** Role in a connection. The roles reply to HELLO differently. */
public enum Role {
    /** Minecraft server side. */
    SERVER,
    /** Minecraft client side. */
    CLIENT
}
