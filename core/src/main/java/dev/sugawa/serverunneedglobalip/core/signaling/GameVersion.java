package dev.sugawa.serverunneedglobalip.core.signaling;

/**
 * Minecraftのバージョン.
 *
 * @param name 表示名. 不明なら空
 * @param protocol プロトコル番号. 不明なら0
 */
public record GameVersion(String name, int protocol) {}
