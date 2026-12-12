package dev.sugawa.serverunneedglobalip.core.server;

import dev.sugawa.serverunneedglobalip.core.SugException;
import dev.sugawa.serverunneedglobalip.core.relay.PlayerAddresses;
import dev.sugawa.serverunneedglobalip.core.relay.ServerRelay;
import dev.sugawa.serverunneedglobalip.core.session.Role;
import dev.sugawa.serverunneedglobalip.core.session.Session;
import dev.sugawa.serverunneedglobalip.core.session.SessionManager;
import dev.sugawa.serverunneedglobalip.core.signaling.ConnectRequest;
import dev.sugawa.serverunneedglobalip.core.stun.NatChecker;
import java.io.IOException;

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

    /** 今のグローバルのアドレスを返信し, hole punchingで接続する. */
    Session connect(ConnectRequest request) throws SugException, IOException {
        request.respond(nat.check());
        return sessions.connect(request.client(), Role.SERVER);
    }

    /** Minecraftとの中継を始める. */
    void relay(Session session) throws IOException {
        ServerRelay.start(session, minecraftPort, addresses);
    }
}
