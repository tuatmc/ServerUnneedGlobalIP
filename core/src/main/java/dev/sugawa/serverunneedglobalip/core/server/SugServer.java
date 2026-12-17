package dev.sugawa.serverunneedglobalip.core.server;

import dev.sugawa.serverunneedglobalip.core.SugException;
import dev.sugawa.serverunneedglobalip.core.config.CommonConfig;
import dev.sugawa.serverunneedglobalip.core.config.ConfigManager;
import dev.sugawa.serverunneedglobalip.core.config.ConfigProvider;
import dev.sugawa.serverunneedglobalip.core.config.ServerConfig;
import dev.sugawa.serverunneedglobalip.core.relay.PlayerAddresses;
import dev.sugawa.serverunneedglobalip.core.session.SessionConfig;
import dev.sugawa.serverunneedglobalip.core.session.SessionManager;
import dev.sugawa.serverunneedglobalip.core.signaling.ConnectionIdFilter;
import dev.sugawa.serverunneedglobalip.core.signaling.http.HttpServerSignaling;
import dev.sugawa.serverunneedglobalip.core.stun.NatChecker;
import dev.sugawa.serverunneedglobalip.core.udp.UdpEndpoint;
import java.io.Closeable;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Predicate;
import java.util.function.Supplier;

/** Minecraftサーバを, グローバルIPアドレス無しで公開する. 1つにつき1回だけ起動できる. */
public final class SugServer implements Closeable {
    /** サーバのSTUNの制限時間に足す, 接続要求の応答を待つ時間の余裕. クライアントの余裕より短くする. */
    private static final Duration RESPONSE_MARGIN = Duration.ofSeconds(5);

    /** 設定. */
    private final ConfigManager config;

    /** SRV_USモードだけで行うこと. */
    private final SrvUsMode srvUsMode;

    /** Minecraftが待ち受けているTCPのポート. */
    private final int minecraftPort;

    /** サーバ一覧に出す, 今の情報の取得元. */
    private final Supplier<Optional<String>> status;

    /** 接続のIDの確認. */
    private final ConnectionIdFilter connectionIds;

    /** 通知先. */
    private final SugServerListener listener;

    /** HELLOを送ってよいクライアントのアドレスか. */
    private final Predicate<InetSocketAddress> reachableClient;

    /** プレイヤーの実際のIP. */
    private final PlayerAddresses playerAddresses = new PlayerAddresses();

    /** 中継に使うもの. */
    private final OpenResources relaying = new OpenResources();

    /** requestの受け付けとserverinfoの更新に使うもの. 中継より先に閉じる. */
    private final OpenResources signaling = new OpenResources();

    /** {@link #start}を呼んだか. */
    private final AtomicBoolean started = new AtomicBoolean();

    /**
     * gameDirectoryは設定の相対パスの基準で, SRV_USモードで作るファイルも置く.
     *
     * @param status Minecraftが通常の問い合わせで返すJSONの取得元. serverinfoを返すたびに, 別のスレッドで呼ぶ
     * @param connectionIds serverinfoと接続要求に答えてよい相手の選び方
     */
    public SugServer(
            ConfigProvider config,
            Path gameDirectory,
            int minecraftPort,
            Supplier<Optional<String>> status,
            ConnectionIdFilter connectionIds,
            SugServerListener listener) {
        this(
                config,
                new SrvUsMode(gameDirectory, config, TunnelOpener::openSrvUs, listener),
                minecraftPort,
                status,
                connectionIds,
                listener,
                GlobalUnicast::contains);
    }

    SugServer(
            ConfigProvider config,
            SrvUsMode srvUsMode,
            int minecraftPort,
            Supplier<Optional<String>> status,
            ConnectionIdFilter connectionIds,
            SugServerListener listener,
            Predicate<InetSocketAddress> reachableClient) {
        this.config = new ConfigManager(config);
        this.srvUsMode = srvUsMode;
        this.minecraftPort = minecraftPort;
        this.status = status;
        this.connectionIds = connectionIds;
        this.listener = listener;
        this.reachableClient = reachableClient;
    }

    /** NATチェックが終わり, 待ち受けを始めるまでブロックする. srv.usにつながるのは待たない. 失敗したら閉じるので, やり直すときは作り直す. */
    public void start() throws SugException, IOException {
        if (!started.compareAndSet(false, true)) {
            throw new IllegalStateException("Already started");
        }
        try {
            open(config.common(), config.server());
        } catch (SugException | IOException | RuntimeException e) {
            close();
            throw e;
        }
    }

    /** Minecraftから見た接続元を, プレイヤーの実際のIPに変換する. */
    public PlayerAddresses playerAddresses() {
        return playerAddresses;
    }

    /** requestの受け付けとserverinfoの更新をやめる. 今の中継は残す. ブロックしない. Minecraftの停止が始まったときに呼ぶ. */
    public void stopAccepting() {
        signaling.close();
    }

    /** 新しい接続を断り, 送り残しを送り終えるまでブロックする. Minecraftがプレイヤーを切断した後に呼ぶ. 2回目以降は何もしない. */
    @Override
    public void close() {
        stopAccepting();
        relaying.close();
    }

    /** 閉じる順の逆に開く. */
    private void open(CommonConfig common, ServerConfig server) throws SugException, IOException {
        UdpEndpoint endpoint = relaying.add(UdpEndpoint.open(server.sugPort()));
        SessionManager sessions = relaying.add(new SessionManager(endpoint, sessionConfig(common)));
        NatChecker nat =
                new NatChecker(endpoint, common.stun1(), common.stun2(), common.checkTimeout());
        InetSocketAddress global = nat.check();
        HttpServerSignaling http = openHttp(common, server);
        ServerAddressesFactory addresses =
                new ServerAddressesFactory(server.serverIp(), common.stun1(), minecraftPort);
        PlayerConnector connector =
                new PlayerConnector(nat, sessions, minecraftPort, playerAddresses);
        http.start(
                addresses.create(global),
                new RequestDispatcher(connector, this::notifyConnectFailed, reachableClient));
        signaling
                .add(
                        new ServerInfoRefresher(
                                server.serverinfoInterval(),
                                () -> http.publish(addresses.create(nat.check())),
                                this::notifyServerInfoFailed))
                .start();
        publish(server, http.address());
    }

    /** HTTPの待ち受けをsrv.usで公開する. HTTPモードでは, 利用者が公開するアドレスを知らせる. */
    private void publish(ServerConfig server, InetSocketAddress listening)
            throws SugException, IOException {
        switch (server.mode()) {
            case SRV_US -> signaling.add(srvUsMode.start(server.srvUs(), listening.getPort()));
            case HTTP -> listener.onHttpModeStarted(listening);
        }
    }

    /** HTTPの待ち受けを用意する. */
    private HttpServerSignaling openHttp(CommonConfig common, ServerConfig server)
            throws IOException {
        Duration responseTimeout = common.checkTimeout().plus(RESPONSE_MARGIN);
        return signaling.add(
                new HttpServerSignaling(server.httpPort(), responseTimeout, status, connectionIds));
    }

    /** セッションの設定を取り出す. */
    private static SessionConfig sessionConfig(CommonConfig common) {
        return new SessionConfig(
                common.helloTimeout(),
                common.helloCount(),
                common.retransmitTimeout(),
                common.ackDelay());
    }

    /** 停止による失敗を除いて通知する. */
    private void notifyServerInfoFailed(Exception cause) {
        if (!signaling.isClosed()) {
            listener.onServerInfoFailed(cause);
        }
    }

    /** 停止による失敗を除いて通知する. */
    private void notifyConnectFailed(InetSocketAddress client, Exception cause) {
        if (!signaling.isClosed()) {
            listener.onConnectFailed(client, cause);
        }
    }
}
