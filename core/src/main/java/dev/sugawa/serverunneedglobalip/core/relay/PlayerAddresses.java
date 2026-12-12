package dev.sugawa.serverunneedglobalip.core.relay;

import dev.sugawa.serverunneedglobalip.core.session.Session;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/** Minecraftから見たTCPの接続元と, プレイヤーの実際のIPの対応. */
public final class PlayerAddresses {
    /** TCPの接続元ごとのセッション. */
    private final Map<InetSocketAddress, Session> sessions = new ConcurrentHashMap<>();

    /** 実際のIPを返す. 中継した接続でなければ空. */
    public Optional<InetAddress> find(InetSocketAddress tcpRemote) {
        return Optional.ofNullable(sessions.get(tcpRemote))
                .map(session -> session.peer().getAddress());
    }

    /** セッションが破棄されるまで登録する. 同じポートが後のセッションに使われていれば, 破棄のときに消さない. */
    void register(InetSocketAddress tcpLocal, Session session) {
        sessions.put(tcpLocal, session);
        session.onClose(() -> sessions.remove(tcpLocal, session));
    }
}
