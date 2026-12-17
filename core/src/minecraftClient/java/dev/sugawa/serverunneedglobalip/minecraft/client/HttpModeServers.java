package dev.sugawa.serverunneedglobalip.minecraft.client;

import dev.sugawa.serverunneedglobalip.core.client.TargetServer;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/** サーバ一覧でHTTPモードのサーバと分かったホスト. 参加するときは, 通常の接続を試さずにこのModで接続する. */
public final class HttpModeServers {
    /** 最後の問い合わせにHTTPで答えたサーバ. 同じホストのIDが違う項目の結果と混ざらないように, IDも含めて覚える. */
    private static final Set<TargetServer> SERVERS = ConcurrentHashMap.newKeySet();

    private HttpModeServers() {}

    /** HTTPモードのサーバと分かっているか. どれかのIDで分かっていればよい. */
    public static boolean contains(String host) {
        return SERVERS.stream().anyMatch(server -> server.host().equalsIgnoreCase(host));
    }

    /** HTTPモードのサーバとして覚える. */
    static void remember(TargetServer server) {
        SERVERS.add(server);
    }

    /** 問い合わせに答えなかったので忘れる. */
    static void forget(TargetServer server) {
        SERVERS.remove(server);
    }

    /** 通常のサーバだったので, どのIDのものも忘れる. */
    static void forgetHost(String host) {
        SERVERS.removeIf(server -> server.host().equalsIgnoreCase(host));
    }
}
