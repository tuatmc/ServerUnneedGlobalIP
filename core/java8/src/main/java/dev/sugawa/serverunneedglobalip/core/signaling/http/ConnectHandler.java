package dev.sugawa.serverunneedglobalip.core.signaling.http;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import java.io.IOException;
import java.io.InputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Arrays;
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
        try {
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
        } finally {
            exchange.close();
        }
    }

    /** Fails all waiting requests and all later ones. */
    void failAll() {
        closed = true;
        waiting.forEach(HttpConnectRequest::fail);
    }

    /** Checks the body and sends the outcome. */
    private void handleBody(HttpExchange exchange) throws IOException {
        byte[] body = readBody(exchange.getRequestBody());
        if (body.length > MAX_BODY_BYTES) {
            HttpReplies.sendError(exchange, HttpReplies.CONTENT_TOO_LARGE, "request too large");
            return;
        }
        Optional<InetSocketAddress> client =
                ConnectJson.read(ConnectJson.CLIENT, new String(body, StandardCharsets.UTF_8));
        if (!client.isPresent()) {
            HttpReplies.sendError(exchange, HttpReplies.BAD_REQUEST, "invalid client address");
            return;
        }
        HandlerThreads.extendCurrent(responseTimeout.plus(REPLY_MARGIN));
        HttpConnectRequest.Outcome outcome = process(client.get());
        HttpReplies.send(exchange, outcome.status(), outcome.body());
    }

    /** Reads the body until it ends or exceeds the limit by one byte. */
    private static byte[] readBody(InputStream in) throws IOException {
        byte[] body = new byte[MAX_BODY_BYTES + 1];
        int size = 0;
        while (size < body.length) {
            int read = in.read(body, size, body.length - size);
            if (read < 0) {
                return Arrays.copyOf(body, size);
            }
            size += read;
        }
        return body;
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
}
