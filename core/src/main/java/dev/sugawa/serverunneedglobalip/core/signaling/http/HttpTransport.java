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

/** 本文の大きさと, 本文までを含めた時間を制限して送る. 別のスレッドから打ち切れる. */
final class HttpTransport implements Closeable {
    /** 応答の本文の上限. Minecraftが返せる最大 (32767文字) のstatusを含むserverinfoも収まる. */
    static final int MAX_BODY_BYTES = 128 * 1024;

    /** HTTPクライアント. リダイレクトはたどらない. */
    private final HttpClient http;

    /** 終わっていない通信. */
    private final Set<CompletableFuture<?>> running = ConcurrentHashMap.newKeySet();

    /** 閉じたか. */
    private volatile boolean closed;

    HttpTransport(HttpClient http) {
        this.http = http;
    }

    /**
     * 応答が終わるまで待つ.
     *
     * @throws ResponseTimeoutException timeoutまでに応答が終わらなかったとき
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

    /** 実行中の通信を打ち切る. */
    @Override
    public void close() {
        closed = true;
        running.forEach(exchange -> exchange.cancel(true));
    }

    /**
     * 応答.
     *
     * @param status ステータス
     * @param body 本文
     */
    record Reply(int status, String body) {}
}
