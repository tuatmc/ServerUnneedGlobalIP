package dev.sugawa.serverunneedglobalip.core.server;

import dev.sugawa.serverunneedglobalip.core.SugException;
import dev.sugawa.serverunneedglobalip.core.relay.PlayerAddresses;
import dev.sugawa.serverunneedglobalip.core.relay.ServerRelay;
import dev.sugawa.serverunneedglobalip.core.session.Role;
import dev.sugawa.serverunneedglobalip.core.session.Session;
import dev.sugawa.serverunneedglobalip.core.session.SessionManager;
import dev.sugawa.serverunneedglobalip.core.signaling.http.HttpConnectRequest;
import dev.sugawa.serverunneedglobalip.core.stun.NatChecker;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.util.Optional;

/**
 * requestを送ってきたプレイヤーとMinecraftをつなぐ.
 *
 * @param nat グローバルのアドレスの取得元
 * @param sessions セッションの作成先
 * @param minecraftPort Minecraftが待ち受けているTCPのポート
 * @param addresses プレイヤーの実際のIPの登録先
 */
record PlayerConnector(
        NatChecker nat, SessionManager sessions, int minecraftPort, PlayerAddresses addresses) {

    /** 今のグローバルのアドレスを返信し, hole punchingで接続する. 同じLANのクライアントは直接つなぐので空. */
    Optional<Session> connect(HttpConnectRequest request) throws SugException, IOException {
        InetSocketAddress global = nat.check();
        request.respond(global);
        if (global.getAddress().equals(request.client().getAddress())) {
            return Optional.empty();
        }
        return Optional.of(sessions.connect(request.client(), Role.SERVER));
    }

    /** Minecraftとの中継を始める. */
    void relay(Session session) throws IOException {
        ServerRelay.start(session, minecraftPort, addresses);
    }
}
