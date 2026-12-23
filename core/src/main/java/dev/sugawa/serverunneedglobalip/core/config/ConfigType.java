package dev.sugawa.serverunneedglobalip.core.config;

/** Config type, which is the side that uses a config item. */
public enum ConfigType {
    /** Client only. */
    CLIENT,
    /** Both server and client. */
    COMMON,
    /** Server only. */
    SERVER
}
