package dev.sugawa.serverunneedglobalip.core.server;

import dev.sugawa.serverunneedglobalip.core.SugException;
import dev.sugawa.serverunneedglobalip.core.config.CommonConfig;
import dev.sugawa.serverunneedglobalip.core.config.ConfigManager;
import dev.sugawa.serverunneedglobalip.core.config.ConfigProvider;
import dev.sugawa.serverunneedglobalip.core.config.ServerConfig;
import dev.sugawa.serverunneedglobalip.core.relay.PlayerAddresses;
import dev.sugawa.serverunneedglobalip.core.session.SessionConfig;
import dev.sugawa.serverunneedglobalip.core.session.SessionManager;
import dev.sugawa.serverunneedglobalip.core.signaling.GameVersion;
import dev.sugawa.serverunneedglobalip.core.signaling.ServerSignaling;
import dev.sugawa.serverunneedglobalip.core.signaling.http.HttpServerSignaling;
import dev.sugawa.serverunneedglobalip.core.signaling.ntfy.NtfyServerSignaling;
import dev.sugawa.serverunneedglobalip.core.stun.NatChecker;
import dev.sugawa.serverunneedglobalip.core.udp.UdpEndpoint;
import java.io.Closeable;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.time.Duration;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Predicate;
import java.util.function.Supplier;

/** Minecraftサーバを, グローバルIPアドレス無しで公開する. 1つにつき1回だけ起動できる. */
public final class SugServer implements Closeable {
    /** 標準のNtfy. */
    private static final URI NTFY_URI = URI.create("https://ntfy.sh");

    /** プレイヤーが入力するアドレスの末尾. */
    private static final String ADDRESS_SUFFIX = ".sug";

    /** HTTPモードで, サーバのSTUNの制限時間に足す, 接続要求の応答を待つ時間の余裕. クライアントの余裕より短くする. */
    private static final Duration HTTP_RESPONSE_MARGIN = Duration.ofSeconds(5);

    /** 設定. */
    private final ConfigManager config;

    /** Minecraftが待ち受けているTCPのポート. */
    private final int minecraftPort;

    /** 最新のMOTDの取得元. */
    private final Supplier<String> motd;

    /** Minecraftのバージョン. */
    private final GameVersion version;

    /** 通知先. */
    private final SugServerListener listener;

    /** 使うNtfy. */
    private final URI ntfyUri;

    /** HELLOを送ってよいクライアントのアドレスか. */
    private final Predicate<InetSocketAddress> reachableClient;

    /** プレイヤーの実際のIP. */
    private final PlayerAddresses playerAddresses = new PlayerAddresses();

    /** 中継に使うもの. */
    private final OpenResources relaying = new OpenResources();

    /** requestの受け付けとserverinfoの送信に使うもの. 中継より先に閉じる. */
    private final OpenResources signaling = new OpenResources();

    /** {@link #start}を呼んだか. */
    private final AtomicBoolean started = new AtomicBoolean();

    /** motdはserverinfoを送るたびに呼ぶ. */
    public SugServer(
            ConfigProvider config,
            int minecraftPort,
            Supplier<String> motd,
            GameVersion version,
            SugServerListener listener) {
        this(config, minecraftPort, motd, version, listener, NTFY_URI, GlobalUnicast::contains);
    }

    SugServer(
            ConfigProvider config,
            int minecraftPort,
            Supplier<String> motd,
            GameVersion version,
            SugServerListener listener,
            URI ntfyUri,
            Predicate<InetSocketAddress> reachableClient) {
        this.config = new ConfigManager(config);
        this.minecraftPort = minecraftPort;
        this.motd = motd;
        this.version = version;
        this.listener = listener;
        this.ntfyUri = ntfyUri;
        this.reachableClient = reachableClient;
    }

    /** NATチェックとserverinfoの送信が終わるまでブロックする. 失敗したら閉じるので, やり直すときは作り直す. */
    public void start() throws SugException, IOException {
        if (!started.compareAndSet(false, true)) {
            throw new IllegalStateException("既に起動しています");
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

    /** requestの受け付けとserverinfoの送信をやめる. 今の中継は残す. ブロックしない. Minecraftの停止が始まったときに呼ぶ. */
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
        ServerSignaling published = openSignaling(common, server);
        ServerInfoFactory infos =
                new ServerInfoFactory(
                        server.serverIp(), common.stun1(), minecraftPort, motd, version);
        PlayerConnector connector =
                new PlayerConnector(nat, sessions, minecraftPort, playerAddresses);
        published.start(
                infos.create(global),
                new RequestDispatcher(connector, this::notifyConnectFailed, reachableClient));
        if (published instanceof HttpServerSignaling http) {
            listener.onHttpModeStarted(http.address());
        }
        signaling
                .add(
                        new ServerInfoRefresher(
                                server.serverinfoInterval(),
                                () -> published.publish(infos.create(nat.check())),
                                this::notifyServerInfoFailed))
                .start();
    }

    /** 設定のモードのシグナリングを用意する. */
    private ServerSignaling openSignaling(CommonConfig common, ServerConfig server)
            throws IOException {
        return switch (server.mode()) {
            case NTFY -> openNtfy(server);
            case HTTP -> openHttp(common, server);
        };
    }

    /** トピックを決めて知らせ, Ntfyとの通信を用意する. */
    private ServerSignaling openNtfy(ServerConfig server) throws IOException {
        String topic = server.topic().isEmpty() ? generateTopic() : server.topic();
        listener.onAddressDecided(topic + ADDRESS_SUFFIX);
        HttpClient http = HttpClient.newHttpClient();
        signaling.add(http::shutdownNow);
        return signaling.add(new NtfyServerSignaling(http, ntfyUri, topic));
    }

    /** トピックを作り, 次の起動でも同じアドレスになるよう設定ファイルに書く. 書けなくても作ったトピックで続ける. */
    private String generateTopic() {
        String topic = TopicGenerator.generate();
        try {
            config.saveTopic(topic);
        } catch (SugException | RuntimeException e) {
            listener.onTopicSaveFailed(e);
        }
        return topic;
    }

    /** HTTPの待ち受けを用意する. Ntfyとは通信しない. */
    private HttpServerSignaling openHttp(CommonConfig common, ServerConfig server)
            throws IOException {
        Duration responseTimeout = common.checkTimeout().plus(HTTP_RESPONSE_MARGIN);
        return signaling.add(new HttpServerSignaling(server.httpPort(), responseTimeout));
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
