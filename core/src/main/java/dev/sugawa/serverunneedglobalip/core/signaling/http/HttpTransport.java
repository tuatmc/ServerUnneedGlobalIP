package dev.sugawa.serverunneedglobalip.core.signaling.http;

import dev.sugawa.serverunneedglobalip.core.signaling.ResponseTimeoutException;
import dev.sugawa.serverunneedglobalip.core.signaling.SignalingException;
import java.io.Closeable;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Set;
import java.util.concurrent.CancellationException;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * Transport that sends requests with limits on the body size and on the time including the body.
 * Can be aborted from another thread.
 */
final class HttpTransport implements Closeable {
    /**
     * Maximum size of a response body. Fits even a serverinfo with the largest status Minecraft can
     * return (32767 characters).
     */
    static final int MAX_BODY_BYTES = 128 * 1024;

    /** HTTP client. Does not follow redirects. */
    private final HttpClient http;

    /** Exchanges that have not finished. */
    private final Set<CompletableFuture<?>> running = ConcurrentHashMap.newKeySet();

    /** Whether this is closed. */
    private volatile boolean closed;

    HttpTransport(HttpClient http) {
        this.http = http;
    }

    /**
     * Sends the request and waits until the response ends.
     *
     * @throws ResponseTimeoutException if the response does not end within {@code timeout}
     */
    Reply send(HttpRequest request, Duration timeout) throws SignalingException {
        CompletableFuture<HttpResponse<String>> exchange =
                http.sendAsync(request, info -> new LimitedBody(MAX_BODY_BYTES));
        running.add(exchange);
        if (closed) {
            exchange.cancel(true);
        }
        try {
            HttpResponse<String> response = exchange.get(timeout.toNanos(), TimeUnit.NANOSECONDS);
            return new Reply(response.statusCode(), response.body());
        } catch (TimeoutException e) {
            throw new ResponseTimeoutException("No response from the HTTP mode server");
        } catch (ExecutionException e) {
            throw new SignalingException(
                    "Could not communicate with the HTTP mode server: " + e.getCause(),
                    e.getCause());
        } catch (CancellationException e) {
            throw new SignalingException("Communication with the HTTP mode server was canceled", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new SignalingException(
                    "Communication with the HTTP mode server was interrupted", e);
        } finally {
            exchange.cancel(true);
            running.remove(exchange);
        }
    }

    /** Aborts running exchanges. */
    @Override
    public void close() {
        closed = true;
        running.forEach(exchange -> exchange.cancel(true));
    }

    /**
     * Response.
     *
     * @param status status code
     * @param body body
     */
    record Reply(int status, String body) {}
}
