package dev.sugawa.serverunneedglobalip.core.signaling;

import java.net.InetSocketAddress;

/**
 * 接続に使うサーバのアドレス.
 *
 * @param global グローバルのアドレス
 * @param lan LANのアドレス
 */
public record ServerAddresses(InetSocketAddress global, InetSocketAddress lan) {}
