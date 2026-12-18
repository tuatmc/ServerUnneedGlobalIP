package dev.sugawa.serverunneedglobalip.minecraft.client;

import dev.sugawa.serverunneedglobalip.core.client.TargetServer;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.SharedConstants;
import net.minecraft.client.multiplayer.resolver.ServerAddress;

/** サーバ一覧でHTTPモードのサーバと分かったホスト. 参加するときは, 通常の接続を試さずにこのModで接続する. */
public final class HttpModeServers {
    /** 最後の問い合わせにHTTPで答えたサーバ. 同じホストのIDが違う項目の結果と混ざらないように, IDも含めて覚える. */
    private static final Set<TargetServer> SERVERS = ConcurrentHashMap.newKeySet();

    private HttpModeServers() {}

    /**
     * 一覧の項目がHTTPモードのサーバか. 一覧の問い合わせと同じく, ポートが付いていれば, 既定のポートでも通常のサーバとして扱う.
     *
     * @param entryAddress 項目に入力されたアドレス
     */
    public static boolean contains(String entryAddress) {
        return containsHost(AddressProperties.removeFrom(entryAddress));
    }

    /**
     * 参加する先がHTTPモードのサーバか. 転送先には必ずポートが付くので, 既定のポートなら付いていないものとして扱う.
     *
     * @param entryAddress 参加に使った項目のアドレス. 転送では転送元のもので, 参加する先と違う
     */
    public static boolean contains(ServerAddress destination, String entryAddress) {
        if (destination.equals(ServerAddress.parseString(entryAddress))) {
            return contains(entryAddress);
        }
        return destination.getPort() == SharedConstants.DEFAULT_MINECRAFT_PORT
                && containsHost(destination.getHost());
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

    /** ホスト名を覚えているか. どれかのIDで分かっていればよい. 覚えたホスト名にポートは付いていない. */
    private static boolean containsHost(String host) {
        return SERVERS.stream().anyMatch(server -> server.host().equalsIgnoreCase(host));
    }
}
