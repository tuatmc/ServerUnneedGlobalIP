package dev.sugawa.serverunneedglobalip.minecraft.client;

import java.net.InetSocketAddress;
import net.minecraft.client.multiplayer.resolver.ServerAddress;

/** サーバのアドレスの扱い. 26.4より前は, ホスト名とポートだけを持つ. */
public final class ServerAddresses {
    private ServerAddresses() {}

    /** 入力されたアドレスを, ホスト名とポートだけにして返す. 他に付くものは無いので, そのまま返す. */
    static String hostAndPort(String address) {
        return address;
    }

    /** 接続先を変える. */
    public static ServerAddress redirect(ServerAddress address, InetSocketAddress destination) {
        return new ServerAddress(destination.getAddress().getHostAddress(), destination.getPort());
    }
}
