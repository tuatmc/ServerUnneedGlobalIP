package dev.sugawa.serverunneedglobalip.core.server;

import dev.sugawa.serverunneedglobalip.core.SugException;
import dev.sugawa.serverunneedglobalip.core.session.Session;
import dev.sugawa.serverunneedglobalip.core.signaling.http.HttpConnectRequest;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Semaphore;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Predicate;

/** requestを1件ごとに別のスレッドで処理する. */
final class RequestDispatcher implements Consumer<HttpConnectRequest> {
    /** 同時に処理する上限. ホスト名を知る第三者がrequestを送り続けても, スレッドとSTUNの問い合わせを増やさない. */
    static final int MAX_CONCURRENT = 16;

    /** 残りの処理できる数. */
    private final Semaphore permits = new Semaphore(MAX_CONCURRENT);

    /** 処理中か接続中のクライアント. */
    private final Set<InetSocketAddress> clients = ConcurrentHashMap.newKeySet();

    /** 接続の手順. */
    private final PlayerConnector connector;

    /** 失敗の通知先. */
    private final BiConsumer<InetSocketAddress, Exception> onFailure;

    /** HELLOを送ってよいクライアントのアドレスか. */
    private final Predicate<InetSocketAddress> reachableClient;

    RequestDispatcher(
            PlayerConnector connector,
            BiConsumer<InetSocketAddress, Exception> onFailure,
            Predicate<InetSocketAddress> reachableClient) {
        this.connector = connector;
        this.onFailure = onFailure;
        this.reachableClient = reachableClient;
    }

    /** 処理を始める. 届かないアドレスと, 処理中か接続中のクライアントからの要求は無視する. */
    @Override
    public void accept(HttpConnectRequest request) {
        InetSocketAddress client = request.client();
        if (!reachableClient.test(client)) {
            request.refuse();
            onFailure.accept(
                    client,
                    new IOException(
                            "Ignored the request because the reported address is not a global"
                                    + " IPv4 address"));
            return;
        }
        if (!clients.add(client)) {
            request.refuse();
            return;
        }
        if (!permits.tryAcquire()) {
            clients.remove(client);
            request.refuse();
            onFailure.accept(
                    client,
                    new IOException(
                            "Ignored the request because there are too many connection requests"));
            return;
        }
        Thread.ofPlatform().name("sug-request").daemon().start(() -> process(request));
    }

    /** 中継を始めるか, 中継が要らないと分かるか, 失敗するまで処理する. */
    private void process(HttpConnectRequest request) {
        try {
            Optional<Session> session = connect(request);
            if (session.isPresent()) {
                connector.relay(session.get());
            }
        } catch (SugException | IOException | RuntimeException e) {
            request.fail();
            onFailure.accept(request.client(), e);
        } finally {
            permits.release();
        }
    }

    /** 接続する. セッションが無いか破棄されたら, 同じクライアントを再び受け付ける. */
    private Optional<Session> connect(HttpConnectRequest request) throws SugException, IOException {
        InetSocketAddress client = request.client();
        try {
            Optional<Session> session = connector.connect(request);
            session.ifPresentOrElse(
                    connected -> connected.onClose(() -> clients.remove(client)),
                    () -> clients.remove(client));
            return session;
        } catch (SugException | IOException | RuntimeException e) {
            clients.remove(client);
            throw e;
        }
    }
}
