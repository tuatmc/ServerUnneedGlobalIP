package dev.sugawa.serverunneedglobalip.core.client;

import dev.sugawa.serverunneedglobalip.core.SugException;
import dev.sugawa.serverunneedglobalip.core.config.ConfigManager;
import dev.sugawa.serverunneedglobalip.core.config.ConfigProvider;
import dev.sugawa.serverunneedglobalip.core.signaling.ClientSignaling;
import dev.sugawa.serverunneedglobalip.core.signaling.ServerInfo;
import dev.sugawa.serverunneedglobalip.core.signaling.ntfy.NtfyClientSignaling;
import java.io.Closeable;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** {@code <TOPIC>.sug}のサーバの情報を取得し, 接続する. どのメソッドも複数のスレッドから同時に呼べる. */
public final class SugClient implements Closeable {
    /** 標準のNtfy. */
    private static final URI NTFY_URI = URI.create("https://ntfy.sh");

    /** 設定. */
    private final ConfigManager config;

    /** 使うNtfy. */
    private final URI ntfyUri;

    /** Ntfyとの通信. */
    private final HttpClient http = HttpClient.newHttpClient();

    /** 開いている接続. */
    private final Set<ClientConnection> connections = new HashSet<>();

    /** 閉じ始めたか. */
    private boolean closed;

    /** 設定は使うたびに読む. */
    public SugClient(ConfigProvider config) {
        this(config, NTFY_URI);
    }

    SugClient(ConfigProvider config, URI ntfyUri) {
        this.config = new ConfigManager(config);
        this.ntfyUri = ntfyUri;
    }

    /** このModで接続するアドレスか. hostはポートを含まない. */
    public static boolean isSugAddress(String host) {
        return SugAddress.matches(host);
    }

    /** NATがhole punchingに対応しているか調べる. 対応していなければ例外を投げる. */
    public void check() throws SugException, IOException {
        try (ClientConnection connection = openConnection()) {
            connection.checkNat();
        }
    }

    /** サーバ一覧に表示する情報を取得する. NATチェックに失敗する環境でも使える. */
    public ServerInfo fetchServerInfo(String host) throws SugException {
        try (ClientSignaling signaling = openSignaling(host)) {
            return signaling.fetchServerInfo();
        }
    }

    /**
     * 接続できるまでブロックし, Minecraftの接続先を返す. 同じLANならサーバのLANのアドレス, 違えばlocalhost.
     *
     * <p>呼び出したスレッドをinterruptすると中断できる. hole punchingの間は, 成否が決まるまで待つ.
     */
    public InetSocketAddress connect(String host) throws SugException, IOException {
        try (ClientSignaling signaling = openSignaling(host)) {
            return openConnection().connect(signaling);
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

    /** アドレスのトピックで通信を用意する. */
    private ClientSignaling openSignaling(String host) throws SugException {
        return new NtfyClientSignaling(http, ntfyUri, SugAddress.topic(host));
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
