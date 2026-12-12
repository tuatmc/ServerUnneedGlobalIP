package dev.sugawa.serverunneedglobalip.core.config;

/** Configを使う側の種類. */
public enum ConfigType {
    /** クライアントのみ. */
    CLIENT,
    /** サーバとクライアントの両方. */
    COMMON,
    /** サーバのみ. */
    SERVER
}
