package dev.sugawa.serverunneedglobalip.core.session;

/** 接続での役割. HELLOの返し方が違う. */
public enum Role {
    /** Minecraftサーバの側. */
    SERVER,
    /** Minecraftクライアントの側. */
    CLIENT
}
