package dev.sugawa.serverunneedglobalip.core.signaling;

import java.net.InetSocketAddress;

/**
 * サーバ一覧の表示と接続に使うサーバの情報.
 *
 * @param global グローバルのアドレス
 * @param lan LANのアドレス
 * @param motd 装飾を含むMOTD. 無ければ空
 * @param version Minecraftのバージョン
 */
public record ServerInfo(
        InetSocketAddress global, InetSocketAddress lan, String motd, GameVersion version) {}
