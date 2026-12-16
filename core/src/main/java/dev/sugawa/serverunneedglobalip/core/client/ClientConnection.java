package dev.sugawa.serverunneedglobalip.core.client;

import dev.sugawa.serverunneedglobalip.core.SugException;
import dev.sugawa.serverunneedglobalip.core.config.CommonConfig;
import dev.sugawa.serverunneedglobalip.core.relay.ClientRelay;
import dev.sugawa.serverunneedglobalip.core.session.Role;
import dev.sugawa.serverunneedglobalip.core.session.Session;
import dev.sugawa.serverunneedglobalip.core.session.SessionConfig;
import dev.sugawa.serverunneedglobalip.core.session.SessionManager;
import dev.sugawa.serverunneedglobalip.core.signaling.ServerAddresses;
import dev.sugawa.serverunneedglobalip.core.signaling.http.HttpClientSignaling;
import dev.sugawa.serverunneedglobalip.core.stun.NatChecker;
import dev.sugawa.serverunneedglobalip.core.udp.UdpEndpoint;
import java.io.Closeable;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.time.Duration;
import java.util.function.Consumer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** 1つの接続で使うUDPポート. STUNからデータの通信まで同じポートを使い続ける. */
final class ClientConnection implements Closeable {
    /** ロガー. */
    private static final Logger LOGGER = LoggerFactory.getLogger(ClientConnection.class);

    /** サーバ側のSTUNの制限時間に足す, responseを待つ時間の余裕. */
    private static final Duration RESPONSE_MARGIN = Duration.ofSeconds(10);

    /** 送受信に使うソケット. */
    private final UdpEndpoint endpoint = UdpEndpoint.open(0);

    /** グローバルのアドレスの取得元. */
    private final NatChecker nat;

    /** サーバとのセッション. */
    private final SessionManager sessions;

    /** responseを待つ時間. */
    private final Duration responseTimeout;

    /** 閉じた後に呼ぶ処理. */
    private final Consumer<ClientConnection> onClosed;

    ClientConnection(CommonConfig config, Consumer<ClientConnection> onClosed) throws IOException {
        nat = new NatChecker(endpoint, config.stun1(), config.stun2(), config.checkTimeout());
        sessions = new SessionManager(endpoint, sessionConfig(config));
        responseTimeout = config.checkTimeout().plus(RESPONSE_MARGIN);
        this.onClosed = onClosed;
    }

    /** セッションの設定を取り出す. */
    private static SessionConfig sessionConfig(CommonConfig config) {
        return new SessionConfig(
                config.helloTimeout(),
                config.helloCount(),
                config.retransmitTimeout(),
                config.ackDelay());
    }

    /** グローバルのアドレスを調べる. */
    InetSocketAddress checkNat() throws SugException {
        return nat.check();
    }

    /** Minecraftの接続先を返す. 中継を始めれば切断したときに, 始めなければすぐに自身を閉じる. */
    InetSocketAddress connect(HttpClientSignaling signaling, Runnable onNatChecked)
            throws SugException, IOException {
        boolean relaying = false;
        try {
            InetSocketAddress self = checkNat();
            notifySafely(onNatChecked);
            ServerAddresses addresses = signaling.fetchServerInfo().addresses();
            if (isSameNetwork(self, addresses.global())) {
                return addresses.lan();
            }
            InetSocketAddress server = signaling.request(self, responseTimeout);
            if (isSameNetwork(self, server)) {
                return addresses.lan();
            }
            InetSocketAddress destination = startRelay(server);
            relaying = true;
            return destination;
        } finally {
            if (!relaying) {
                close();
            }
        }
    }

    /** 通知先の失敗で接続を止めない. */
    private static void notifySafely(Runnable onNatChecked) {
        try {
            onNatChecked.run();
        } catch (RuntimeException e) {
            LOGGER.warn("Failed to notify the completion of the NAT check", e);
        }
    }

    /** グローバルのIPが一致すれば, 同じLANにいるとみなす. */
    private static boolean isSameNetwork(InetSocketAddress self, InetSocketAddress server) {
        return self.getAddress().equals(server.getAddress());
    }

    /** hole punchingで接続し, 中継を始める. */
    private InetSocketAddress startRelay(InetSocketAddress server)
            throws SugException, IOException {
        Session session = sessions.connect(server, Role.CLIENT);
        session.onClose(this::close);
        return ClientRelay.start(session);
    }

    /** 送り残しを送り終えてから閉じる. 何度呼んでもよい. */
    @Override
    public void close() {
        sessions.close();
        try {
            endpoint.close();
        } catch (IOException e) {
            LOGGER.warn("Failed to close the UDP socket", e);
        }
        onClosed.accept(this);
    }
}
