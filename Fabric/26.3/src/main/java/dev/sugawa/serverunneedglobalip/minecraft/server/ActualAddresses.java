package dev.sugawa.serverunneedglobalip.minecraft.server;

import dev.sugawa.serverunneedglobalip.core.relay.PlayerAddresses;
import java.net.InetSocketAddress;
import java.net.SocketAddress;

/** Minecraftから見た接続元を, プレイヤーの実際のIPに置き換える. 専用サーバは1つのプロセスに1つなので, 静的に持つ. */
public final class ActualAddresses {
    /** 中継しているプレイヤーの実際のIP. 中継を始める前と終えた後は空. */
    private static volatile PlayerAddresses players = new PlayerAddresses();

    private ActualAddresses() {}

    /** 使う対応を決める. 中継を始める前に呼ぶ. */
    static void use(PlayerAddresses addresses) {
        players = addresses;
    }

    /** 中継した接続なら, IPだけを実際のものにして返す. ポートは変えず, 同じIPの接続をログで区別できるようにする. それ以外はそのまま返す. */
    public static SocketAddress resolve(SocketAddress remote) {
        if (!(remote instanceof InetSocketAddress tcpRemote)) {
            return remote;
        }
        return players.find(tcpRemote)
                .map(actual -> new InetSocketAddress(actual, tcpRemote.getPort()))
                .orElse(tcpRemote);
    }
}
