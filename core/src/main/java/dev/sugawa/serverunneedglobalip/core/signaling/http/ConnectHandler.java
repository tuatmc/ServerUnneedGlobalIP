package dev.sugawa.serverunneedglobalip.core.signaling.http;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import dev.sugawa.serverunneedglobalip.core.signaling.ConnectRequest;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

/** {@code POST /connect}を接続要求として渡し, サーバのアドレスが決まるまで待って返す. */
final class ConnectHandler implements HttpHandler {
    /** パス. */
    static final String PATH = "/connect";

    /** サーバのアドレスを待った後, 応答を書き終えるまでの余裕. */
    private static final Duration REPLY_MARGIN = Duration.ofSeconds(5);

    /** 本文の上限. 正しい要求は100バイトに満たない. */
    static final int MAX_BODY_BYTES = 1024;

    /** 要求の渡し先. */
    private final Consumer<ConnectRequest> onRequest;

    /** 受け付ける数の制限. */
    private final RequestRateLimit rateLimit;

    /** サーバのアドレスが決まるまで待つ時間. */
    private final Duration responseTimeout;

    /** 応答を待っている要求. */
    private final Set<HttpConnectRequest> waiting = ConcurrentHashMap.newKeySet();

    /** 閉じたか. 閉じた後に届いた要求は, 渡さずに失敗にする. */
    private volatile boolean closed;

    ConnectHandler(
            Consumer<ConnectRequest> onRequest,
            RequestRateLimit rateLimit,
            Duration responseTimeout) {
        this.onRequest = onRequest;
        this.rateLimit = rateLimit;
        this.responseTimeout = responseTimeout;
    }

    /** 1件の要求に答える. */
    @Override
    public void handle(HttpExchange exchange) throws IOException {
        try (exchange) {
            if (!HttpReplies.accepts(exchange, PATH, "POST")) {
                return;
            }
            if (!rateLimit.tryAcquire()) {
                String retryAfter = Long.toString(rateLimit.secondsUntilNext());
                exchange.getResponseHeaders().set("Retry-After", retryAfter);
                HttpReplies.sendError(exchange, HttpReplies.TOO_MANY_REQUESTS, "too many requests");
                return;
            }
            handleBody(exchange);
        }
    }

    /** 待っている要求と, 以後の要求をすべて失敗にする. */
    void failAll() {
        closed = true;
        waiting.forEach(HttpConnectRequest::fail);
    }

    /** 本文を確かめ, 結果を返す. */
    private void handleBody(HttpExchange exchange) throws IOException {
        byte[] body = exchange.getRequestBody().readNBytes(MAX_BODY_BYTES + 1);
        if (body.length > MAX_BODY_BYTES) {
            HttpReplies.sendError(exchange, HttpReplies.CONTENT_TOO_LARGE, "request too large");
            return;
        }
        Optional<InetSocketAddress> client =
                ConnectJson.read(ConnectJson.CLIENT, new String(body, StandardCharsets.UTF_8));
        if (client.isEmpty()) {
            HttpReplies.sendError(exchange, HttpReplies.BAD_REQUEST, "invalid client address");
            return;
        }
        HandlerThreads.extendCurrent(responseTimeout.plus(REPLY_MARGIN));
        reply(exchange, process(client.get()));
    }

    /** 要求を渡し, 結果を待つ. */
    private HttpConnectRequest.Outcome process(InetSocketAddress client) {
        HttpConnectRequest request = new HttpConnectRequest(client);
        waiting.add(request);
        try {
            if (closed) {
                request.fail();
            } else {
                onRequest.accept(request);
            }
            return request.await(responseTimeout);
        } finally {
            waiting.remove(request);
        }
    }

    /** 結果を返す. */
    private static void reply(HttpExchange exchange, HttpConnectRequest.Outcome outcome)
            throws IOException {
        switch (outcome) {
            case HttpConnectRequest.Responded responded ->
                    HttpReplies.send(
                            exchange,
                            HttpReplies.OK,
                            ConnectJson.write(ConnectJson.SERVER, responded.server()));
            case HttpConnectRequest.Refused refused ->
                    HttpReplies.sendError(exchange, HttpReplies.TOO_MANY_REQUESTS, "server busy");
            case HttpConnectRequest.Failed failed ->
                    HttpReplies.sendError(
                            exchange, HttpReplies.SERVICE_UNAVAILABLE, "server could not respond");
        }
    }
}
