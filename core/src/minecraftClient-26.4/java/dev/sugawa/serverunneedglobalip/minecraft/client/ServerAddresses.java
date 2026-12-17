package dev.sugawa.serverunneedglobalip.minecraft.client;

import java.net.InetSocketAddress;
import net.minecraft.client.multiplayer.resolver.ServerAddress;

/** サーバのアドレスの扱い. 26.4からは, ホスト名とポートのほかに, サーバに渡すIDや値を付けられる. */
public final class ServerAddresses {
    private ServerAddresses() {}

    /** {@code ID@ホスト名?値}の形のアドレスを, ホスト名とポートだけにして返す. Minecraftと同じ順で分ける. */
    static String hostAndPort(String address) {
        int queryStart = address.lastIndexOf('?');
        String withoutQuery = queryStart < 0 ? address : address.substring(0, queryStart);
        return withoutQuery.substring(withoutQuery.indexOf('@') + 1);
    }

    /** サーバに渡すIDや値を残して, 接続先だけを変える. */
    public static ServerAddress redirect(ServerAddress address, InetSocketAddress destination) {
        return address.withHostAndPort(
                destination.getAddress().getHostAddress(), destination.getPort());
    }
}
