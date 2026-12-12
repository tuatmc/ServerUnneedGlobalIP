package dev.sugawa.serverunneedglobalip.core.server;

import dev.sugawa.serverunneedglobalip.core.SugException;
import dev.sugawa.serverunneedglobalip.core.signaling.GameVersion;
import dev.sugawa.serverunneedglobalip.core.signaling.ServerInfo;
import dev.sugawa.serverunneedglobalip.core.stun.StunServerResolver;
import dev.sugawa.serverunneedglobalip.core.udp.LocalRoute;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.util.function.Supplier;

/**
 * 送る時点のserverinfoを作る.
 *
 * @param serverIp 設定されたLANのIPアドレス. 空なら自動で取得する
 * @param stunServer LANのIPアドレスを調べるための, 外側の宛先
 * @param minecraftPort Minecraftが待ち受けているTCPのポート
 * @param motd 最新のMOTDの取得元
 * @param version Minecraftのバージョン
 */
record ServerInfoFactory(
        String serverIp,
        String stunServer,
        int minecraftPort,
        Supplier<String> motd,
        GameVersion version) {

    /** 今のLANのアドレスとMOTDで作る. */
    ServerInfo create(InetSocketAddress global) throws SugException, IOException {
        InetSocketAddress lan = new InetSocketAddress(lanAddress(), minecraftPort);
        return new ServerInfo(global, lan, motd.get(), version);
    }

    /** 設定が無ければ, 外側への経路で使うアドレスを選ぶ. */
    private InetAddress lanAddress() throws SugException, IOException {
        return serverIp.isEmpty()
                ? LocalRoute.to(StunServerResolver.resolve(stunServer)).address()
                : InetAddress.getByName(serverIp);
    }
}
