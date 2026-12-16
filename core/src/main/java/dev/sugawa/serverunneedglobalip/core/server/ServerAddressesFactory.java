package dev.sugawa.serverunneedglobalip.core.server;

import dev.sugawa.serverunneedglobalip.core.SugException;
import dev.sugawa.serverunneedglobalip.core.signaling.ServerAddresses;
import dev.sugawa.serverunneedglobalip.core.stun.StunServerResolver;
import dev.sugawa.serverunneedglobalip.core.udp.LocalRoute;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;

/**
 * serverinfoで返す, 今のアドレスを作る.
 *
 * @param serverIp 設定されたLANのIPアドレス. 空なら自動で取得する
 * @param stunServer LANのIPアドレスを調べるための, 外側の宛先
 * @param minecraftPort Minecraftが待ち受けているTCPのポート
 */
record ServerAddressesFactory(String serverIp, String stunServer, int minecraftPort) {

    /** 今のLANのアドレスで作る. */
    ServerAddresses create(InetSocketAddress global) throws SugException, IOException {
        InetSocketAddress lan = new InetSocketAddress(lanAddress(), minecraftPort);
        return new ServerAddresses(global, lan);
    }

    /** 設定が無ければ, 外側への経路で使うアドレスを選ぶ. */
    private InetAddress lanAddress() throws SugException, IOException {
        return serverIp.isEmpty()
                ? LocalRoute.to(StunServerResolver.resolve(stunServer)).address()
                : InetAddress.getByName(serverIp);
    }
}
