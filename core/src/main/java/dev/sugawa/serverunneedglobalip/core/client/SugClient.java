package dev.sugawa.serverunneedglobalip.core.client;

import dev.sugawa.serverunneedglobalip.core.SugException;
import dev.sugawa.serverunneedglobalip.core.config.ConfigManager;
import dev.sugawa.serverunneedglobalip.core.config.ConfigProvider;
import dev.sugawa.serverunneedglobalip.core.signaling.ClientSignaling;
import dev.sugawa.serverunneedglobalip.core.signaling.ServerInfo;
import dev.sugawa.serverunneedglobalip.core.signaling.http.HttpClientSignaling;
import dev.sugawa.serverunneedglobalip.core.signaling.ntfy.NtfyClientSignaling;
import java.io.Closeable;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Function;

/**
 * {@code <TOPIC>.sug}のサーバと, HTTPモードのサーバの情報を取得し, 接続する. どのメソッドも複数のスレッドから同時に呼べる.
 *
 * <p>{@code .sug}で終わるホストはNtfyモード, それ以外はHTTPモードのサーバとして扱う.
 */
public final class SugClient implements Closeable {
    /** 標準のNtfy. */
    private static final URI NTFY_URI = URI.create("https://ntfy.sh");

    /** 設定. */
    private final ConfigManager config;

    /** 使うNtfy. */
    private final URI ntfyUri;

    /** HTTPモードのサーバのホスト名から, 問い合わせ先のURLを作る. */
    private final Function<String, URI> httpBaseUri;

    /** Ntfyとの通信. */
    private final HttpClient http = HttpClient.newHttpClient();

    /** サーバ一覧の問い合わせ. */
    private final ServerListing listing = new ServerListing(System::nanoTime);

    /** 開いている接続. */
    private final Set<ClientConnection> connections = new HashSet<>();

    /** 閉じ始めたか. */
    private boolean closed;

    /** 設定は使うたびに読む. */
    public SugClient(ConfigProvider config) {
        this(config, NTFY_URI, SugClient::httpsBaseUri);
    }

    SugClient(ConfigProvider config, URI ntfyUri, Function<String, URI> httpBaseUri) {
        this.config = new ConfigManager(config);
        this.ntfyUri = ntfyUri;
        this.httpBaseUri = httpBaseUri;
    }

    /** Ntfyモードのアドレスか. hostはポートを含まない. */
    public static boolean isSugAddress(String host) {
        return SugAddress.matches(host);
    }

    /**
     * HTTPモードのサーバでありうるアドレスか. 通常のサーバに問い合わせを送らないように, 試す対象を絞る.
     *
     * @param address プレイヤーが入力したままのアドレス. ポートが付いていればfalse
     */
    public static boolean mayBeHttpServer(String address) {
        return HttpServerAddress.isCandidate(address);
    }

    /**
     * サーバ一覧に表示するものを, serverinfoの取得とNATチェックが両方終わるまでブロックして返す.
     *
     * <p>結果は失敗も含め, 終わってから10秒間使い回す. serverinfoを取得できなければ, NATチェックを待たずに例外を投げる. HTTPモードでは,
     * serverinfoを取得できてからNATチェックを始める.
     *
     * <p>呼び出したスレッドをinterruptすると中断できる. 始めた問い合わせは, 同じ結果を待つ他の呼び出しのために, それぞれの制限時間まで続ける.
     */
    public ListedServer list(String host) throws SugException, IOException {
        String key = listingKey(host);
        return isSugAddress(host)
                ? listing.list(key, () -> fetchServerInfo(host), this::checkNat)
                : listing.listAfterInfo(key, () -> fetchServerInfo(host), this::checkNat);
    }

    /**
     * 接続できるまでブロックし, Minecraftの接続先を返す. 同じLANならサーバのLANのアドレス, 違えばlocalhost.
     *
     * <p>呼び出したスレッドをinterruptすると中断できる. hole punchingの間は, 成否が決まるまで待つ.
     *
     * @param onNatChecked NATチェックに成功した直後に, 呼び出したスレッドで1回だけ呼ぶ. 失敗したら呼ばない. 非検査例外を投げても接続は続ける
     */
    public InetSocketAddress connect(String host, Runnable onNatChecked)
            throws SugException, IOException {
        try (ClientSignaling signaling = openSignaling(host)) {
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
    private ServerInfo fetchServerInfo(String host) throws SugException {
        try (ClientSignaling signaling = openSignaling(host)) {
            return signaling.fetchServerInfo();
        }
    }

    /** NATがhole punchingに対応しているか調べる. 対応していなければ例外を投げる. */
    private InetSocketAddress checkNat() throws SugException, IOException {
        try (ClientConnection connection = openConnection()) {
            return connection.checkNat();
        }
    }

    /** モードに合った通信を用意する. */
    private ClientSignaling openSignaling(String host) throws InvalidSugAddressException {
        if (isSugAddress(host)) {
            return new NtfyClientSignaling(http, ntfyUri, SugAddress.topic(host));
        }
        return new HttpClientSignaling(http, httpBaseUri.apply(HttpServerAddress.host(host)));
    }

    /** 一覧の結果を使い回す単位. モードが違えば別にする. */
    private static String listingKey(String host) throws InvalidSugAddressException {
        return isSugAddress(host)
                ? "ntfy:" + SugAddress.topic(host)
                : "https:" + HttpServerAddress.host(host);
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
        throw new IOException("既に閉じられています");
    }

    /** 閉じた接続を忘れる. */
    private synchronized void forget(ClientConnection connection) {
        connections.remove(connection);
    }
}
