package dev.sugawa.serverunneedglobalip.core.client;

import dev.sugawa.serverunneedglobalip.core.signaling.ServerInfo;
import java.util.Optional;

/**
 * サーバ一覧に表示するもの.
 *
 * @param info サーバの情報
 * @param natFailure NATチェックに失敗した理由. 成功すれば空
 */
public record ListedServer(ServerInfo info, Optional<Exception> natFailure) {}
