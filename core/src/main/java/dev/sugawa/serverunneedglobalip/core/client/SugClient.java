package dev.sugawa.serverunneedglobalip.core.client;

import dev.sugawa.serverunneedglobalip.core.SugException;
import dev.sugawa.serverunneedglobalip.core.config.ConfigManager;
import dev.sugawa.serverunneedglobalip.core.config.ConfigProvider;
import dev.sugawa.serverunneedglobalip.core.signaling.ServerInfo;
import dev.sugawa.serverunneedglobalip.core.signaling.http.HttpClientSignaling;
import java.io.Closeable;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Function;

/** HTTPモードのサーバの情報を取得し, 接続する. どのメソッドも複数のスレッドから同時に呼べる. */
public final class SugClient implements Closeable {
    /** 設定. */
    private final ConfigManager config;

    /** HTTPモードのサーバのホスト名から, 問い合わせ先のURLを作る. */
    private final Function<String, URI> httpBaseUri;

    /** サーバとの通信. */
    private final HttpClient http = HttpClient.newHttpClient();

    /** サーバ一覧の問い合わせ. */
    private final ServerListing listing = new ServerListing(System::nanoTime);

    /** 開いている接続. */
    private final Set<ClientConnection> connections = new HashSet<>();

    /** 閉じ始めたか. */
    private boolean closed;

    /** 設定は使うたびに読む. */
    public SugClient(ConfigProvider config) {
        this(config, SugClient::httpsBaseUri);
    }

    SugClient(ConfigProvider config, Function<String, URI> httpBaseUri) {
        this.config = new ConfigManager(config);
        this.httpBaseUri = httpBaseUri;
    }

    /**
     * HTTPモードのサーバでありうるアドレスか. 通常のサーバに問い合わせを送らないように, 試す対象を絞る.
     *
     * @param address プレイヤーが入力したアドレスのホスト名とポート. ポートが付いていればfalse
     */
    public static boolean mayBeHttpServer(String address) {
        return HttpServerAddress.isCandidate(address);
    }

    /**
     * サーバ一覧に表示するものを, serverinfoの取得とNATチェックが両方終わるまでブロックして返す.
     *
     * <p>結果は失敗も含め, 終わってから10秒間使い回す. serverinfoを取得できてからNATチェックを始め, 取得できなければ例外を投げる.
     *
     * <p>呼び出したスレッドをinterruptすると中断できる. 始めた問い合わせは, 同じ結果を待つ他の呼び出しのために, それぞれの制限時間まで続ける.
     */
    public ListedServer list(TargetServer server) throws SugException, IOException {
        return listing.list(server, () -> fetchServerInfo(server), this::checkNat);
    }

    /**
     * 接続できるまでブロックし, Minecraftの接続先を返す. 同じLANならサーバのLANのアドレス, 違えばlocalhost.
     *
     * <p>呼び出したスレッドをinterruptすると中断できる. hole punchingの間は, 成否が決まるまで待つ.
     *
     * @param onNatChecked NATチェックに成功した直後に, 呼び出したスレッドで1回だけ呼ぶ. 失敗したら呼ばない. 非検査例外を投げても接続は続ける
     */
    public InetSocketAddress connect(TargetServer server, Runnable onNatChecked)
            throws SugException, IOException {
        try (HttpClientSignaling signaling = openSignaling(server)) {
            return openConnection().connect(signaling, onNatChecked);
        }
    }

    /** 実行中の処理を打ち切り, 接続の送り残しを送り終えるまでブロックする. */
    @Override
    public void close() {
        List<ClientConnection> remaining;
        synchronized (this) {
            closed = true;
            remaining = List.copyOf(connections);
        }
        http.shutdownNow();
        remaining.forEach(ClientConnection::close);
    }

    /** 最新のserverinfoを取得する. */
    private ServerInfo fetchServerInfo(TargetServer server) throws SugException {
        try (HttpClientSignaling signaling = openSignaling(server)) {
            return signaling.fetchServerInfo();
        }
    }

    /** NATがhole punchingに対応しているか調べる. 対応していなければ例外を投げる. */
    private InetSocketAddress checkNat() throws SugException, IOException {
        try (ClientConnection connection = openConnection()) {
            return connection.checkNat();
        }
    }

    /** サーバとの通信を用意する. */
    private HttpClientSignaling openSignaling(TargetServer server) {
        URI baseUri = httpBaseUri.apply(HttpServerAddress.host(server.host()));
        return new HttpClientSignaling(http, baseUri, server.connectionId());
    }

    /** 実際のトンネルに問い合わせるURL. */
    private static URI httpsBaseUri(String host) {
        return URI.create("https://" + host + "/");
    }

    /** 閉じるまで覚えておく接続を開く. */
    private ClientConnection openConnection() throws SugException, IOException {
        ClientConnection connection = new ClientConnection(config.common(), this::forget);
        synchronized (this) {
            if (!closed) {
                connections.add(connection);
                return connection;
            }
        }
        connection.close();
        throw new IOException("Already closed");
    }

    /** 閉じた接続を忘れる. */
    private synchronized void forget(ClientConnection connection) {
        connections.remove(connection);
    }
}
