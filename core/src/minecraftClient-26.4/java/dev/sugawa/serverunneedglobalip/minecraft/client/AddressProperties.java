package dev.sugawa.serverunneedglobalip.minecraft.client;

import java.net.InetSocketAddress;
import net.minecraft.client.multiplayer.resolver.ServerAddress;

/** ホスト名とポートのほかに, アドレスに付いた値 (サーバに渡すIDなど) の扱い. 26.4から付けられる. */
public final class AddressProperties {
    private AddressProperties() {}

    /** {@code ID@ホスト名?キー=値}の形のアドレスから, ホスト名とポートだけを取り出す. Minecraftと同じ順で分ける. */
    static String removeFrom(String address) {
        int queryStart = address.lastIndexOf('?');
        String withoutQuery = queryStart < 0 ? address : address.substring(0, queryStart);
        return withoutQuery.substring(withoutQuery.indexOf('@') + 1);
    }

    /** 付いた値を残して, 接続先だけを変える. */
    public static ServerAddress redirect(ServerAddress address, InetSocketAddress destination) {
        return address.withHostAndPort(
                destination.getAddress().getHostAddress(), destination.getPort());
    }
}
