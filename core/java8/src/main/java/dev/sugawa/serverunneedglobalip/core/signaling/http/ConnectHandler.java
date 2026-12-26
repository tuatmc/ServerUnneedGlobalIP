package dev.sugawa.serverunneedglobalip.core.signaling.http;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

/**
 * Handler that passes {@code POST /connect} on as a connect request, waits until the server address
 * is decided, and returns it.
 */
final class ConnectHandler implements HttpHandler {
    /** Path. */
    static final String PATH = "/connect";

    /** Extra time to finish writing the response after waiting for the server address. */
    private static final Duration REPLY_MARGIN = Duration.ofSeconds(5);

    /** Maximum body size. A valid request is under 100 bytes. */
    static final int MAX_BODY_BYTES = 1024;

    /** Receiver of the requests. */
    private final Consumer<HttpConnectRequest> onRequest;

    /** Limit on the number of accepted requests. */
    private final RequestRateLimit rateLimit;

    /** Time to wait until the server address is decided. */
    private final Duration responseTimeout;

    /** Requests waiting for a response. */
    private final Set<HttpConnectRequest> waiting = ConcurrentHashMap.newKeySet();

    /** Whether this is closed. Requests that arrive after closing fail without being passed on. */
    private volatile boolean closed;

    ConnectHandler(
            Consumer<HttpConnectRequest> onRequest,
            RequestRateLimit rateLimit,
            Duration responseTimeout) {
        this.onRequest = onRequest;
        this.rateLimit = rateLimit;
        this.responseTimeout = responseTimeout;
    }

    /** Answers one request. */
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

    /** Fails all waiting requests and all later ones. */
    void failAll() {
        closed = true;
        waiting.forEach(HttpConnectRequest::fail);
    }

    /** Checks the body and sends the outcome. */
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

    /** Passes the request on and waits for the outcome. */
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

    /** Sends the outcome. */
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
