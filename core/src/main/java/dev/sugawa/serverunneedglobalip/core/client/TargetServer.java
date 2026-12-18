package dev.sugawa.serverunneedglobalip.core.client;

import java.util.Locale;
import java.util.Optional;

/**
 * プレイヤーが入力したサーバ. 同じホストでも, IDが違えばサーバの答えが変わるので区別する.
 *
 * @param host ホスト名. 小文字にする
 * @param connectionId サーバに渡す接続のID. 無ければ空
 */
public record TargetServer(String host, Optional<String> connectionId) {
    public TargetServer {
        host = host.toLowerCase(Locale.ROOT);
    }

    /** ログに出ないように, IDを除く. */
    @Override
    public String toString() {
        return host;
    }
}
