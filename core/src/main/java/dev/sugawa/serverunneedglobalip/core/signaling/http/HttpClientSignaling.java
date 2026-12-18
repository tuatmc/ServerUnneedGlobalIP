package dev.sugawa.serverunneedglobalip.core.signaling.http;

import dev.sugawa.serverunneedglobalip.core.signaling.ResponseTimeoutException;
import dev.sugawa.serverunneedglobalip.core.signaling.ServerInfo;
import dev.sugawa.serverunneedglobalip.core.signaling.ServerInfoJson;
import dev.sugawa.serverunneedglobalip.core.signaling.ServerInfoNotFoundException;
import dev.sugawa.serverunneedglobalip.core.signaling.SignalingException;
import dev.sugawa.serverunneedglobalip.core.signaling.SignalingLimitException;
import java.io.Closeable;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpRequest.BodyPublishers;
import java.time.Duration;
import java.util.Optional;

/** HTTPモードのクライアント側のシグナリング. */
public final class HttpClientSignaling implements Closeable {
    /** serverinfoの応答を待つ時間. */
    private static final Duration FETCH_TIMEOUT = Duration.ofSeconds(10);

    /** 通信. */
    private final HttpTransport transport;

    /** サーバのURL. 末尾は/. */
    private final URI baseUri;

    /** 全てのリクエストに付ける接続のID. */
    private final Optional<String> connectionId;

    /** baseUriは{@code https://<ホスト名>/}の形. */
    public HttpClientSignaling(HttpClient http, URI baseUri, Optional<String> connectionId) {
        this.transport = new HttpTransport(http);
        this.baseUri = baseUri;
        this.connectionId = connectionId;
    }

    /** {@code GET /serverinfo}で取得する. */
    public ServerInfo fetchServerInfo() throws SignalingException {
        HttpTransport.Reply reply =
                transport.send(request(ServerInfoHandler.PATH).GET().build(), FETCH_TIMEOUT);
        return switch (reply.status()) {
            case HttpReplies.OK -> ServerInfoJson.decode(reply.body());
            case HttpReplies.NOT_FOUND ->
                    throw new ServerInfoNotFoundException("Not an HTTP mode server");
            default -> throw unexpected(reply);
        };
    }

    /** {@code POST /connect}で自分のアドレスを送り, サーバのアドレスを受け取る. */
    public InetSocketAddress request(InetSocketAddress self, Duration timeout)
            throws SignalingException {
        String body = ConnectJson.write(ConnectJson.CLIENT, self);
        HttpRequest request =
                request(ConnectHandler.PATH)
                        .header("Content-Type", "application/json")
                        .POST(BodyPublishers.ofString(body))
                        .build();
        HttpTransport.Reply reply = transport.send(request, timeout);
        return switch (reply.status()) {
            case HttpReplies.OK ->
                    ConnectJson.read(ConnectJson.SERVER, reply.body())
                            .orElseThrow(() ->
                                    new SignalingException("Could not read the server address"));
            case HttpReplies.TOO_MANY_REQUESTS ->
                    throw new SignalingLimitException(
                            "Reached the connection request limit of the HTTP mode server");
            case HttpReplies.SERVICE_UNAVAILABLE ->
                    throw new ResponseTimeoutException("The server could not return its address");
            default -> throw unexpected(reply);
        };
    }

    /** 実行中の通信を打ち切る. */
    @Override
    public void close() {
        transport.close();
    }

    /** リクエストを作り始める. 切れた接続を使い回さないようHTTP/1.1にする. 使えないURLの例外の文に入らないように, IDは後から付ける. */
    private HttpRequest.Builder request(String path) {
        String target = ConnectionIdQuery.appendTo(path.substring(1), connectionId);
        return HttpRequest.newBuilder(baseUri)
                .uri(baseUri.resolve(target))
                .version(HttpClient.Version.HTTP_1_1)
                .header("Accept", "application/json");
    }

    /** 想定外のステータス. */
    private static SignalingException unexpected(HttpTransport.Reply reply) {
        return new SignalingException(
                "The HTTP mode server returned an error: HTTP " + reply.status());
    }
}
