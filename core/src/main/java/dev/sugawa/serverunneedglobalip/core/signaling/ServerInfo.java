package dev.sugawa.serverunneedglobalip.core.signaling;

import java.util.Optional;

/**
 * サーバ一覧の表示と接続に使うサーバの情報.
 *
 * @param addresses サーバのアドレス
 * @param status Minecraftが通常の問い合わせで返すJSON. 返さないサーバなら空
 */
public record ServerInfo(ServerAddresses addresses, Optional<String> status) {}
