package dev.sugawa.serverunneedglobalip.minecraft.client;

import java.net.InetSocketAddress;
import net.minecraft.client.multiplayer.resolver.ServerAddress;

/** ホスト名とポートのほかに, アドレスに付いた値の扱い. 26.4より前のMinecraftには無い. */
public final class AddressProperties {
    private AddressProperties() {}

    /** 入力されたアドレスから値を除く. 付くことが無いので, そのまま返す. */
    static String removeFrom(String address) {
        return address;
    }

    /** 接続先を変える. */
    public static ServerAddress redirect(ServerAddress address, InetSocketAddress destination) {
        return new ServerAddress(destination.getAddress().getHostAddress(), destination.getPort());
    }
}
