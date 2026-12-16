package dev.sugawa.serverunneedglobalip.minecraft.client;

import dev.sugawa.serverunneedglobalip.core.SugException;
import dev.sugawa.serverunneedglobalip.core.client.ListedServer;
import java.io.IOException;
import java.net.UnknownHostException;
import java.time.Duration;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import net.minecraft.client.multiplayer.ServerData;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 通常のサーバとして問い合わせ, つながらないときだけHTTPモードのサーバとしても問い合わせる.
 *
 * <p>通常のサーバに届いたサーバには, HTTPの問い合わせを送らない.
 */
final class HttpModePing {
    /** 通常の接続を待つ時間. 過ぎてもつながらなければ, 通常の接続を待ちながらHTTPも試す. */
    static final Duration NORMAL_CONNECT_GRACE = Duration.ofSeconds(5);

    /** ロガー. */
    private static final Logger LOGGER = LoggerFactory.getLogger(HttpModePing.class);

    /** バニラの問い合わせを動かしているスレッドか. */
    private static final ThreadLocal<Boolean> NORMAL = ThreadLocal.withInitial(() -> false);

    private HttpModePing() {}

    /** バニラの問い合わせの中か. このときは横取りしない. */
    static boolean isNormalPing() {
        return NORMAL.get();
    }

    /** 通常のサーバならバニラに任せ, HTTPモードのサーバなら取得した情報を表示する. */
    static void ping(ServerData data, String host, Runnable onPongResponse, NormalPing normalPing)
            throws UnknownHostException {
        CompletableFuture<Void> normal = startNormal(normalPing);
        if (connectsNormally(normal)) {
            HttpModeServers.forget(host);
            return;
        }
        Optional<ListedServer> listed = tryHttp(host);
        if (listed.isEmpty()) {
            HttpModeServers.forget(host);
            awaitNormal(normal);
            return;
        }
        HttpModeServers.remember(host);
        SugServerPing.show(data, host, listed.get(), normalPing);
        onPongResponse.run();
    }

    /** バニラの問い合わせを別のスレッドで始める. */
    private static CompletableFuture<Void> startNormal(NormalPing normalPing) {
        CompletableFuture<Void> result = new CompletableFuture<>();
        Thread.ofPlatform()
                .name("sug-normal-ping")
                .daemon()
                .start(() -> {
                    NORMAL.set(true);
                    try {
                        normalPing.ping();
                        result.complete(null);
                    } catch (Throwable e) {
                        result.completeExceptionally(e);
                    }
                });
        return result;
    }

    /** 待つ時間の内に, バニラが接続できたか. 名前を解決できずに終わった場合も含む. */
    private static boolean connectsNormally(CompletableFuture<Void> normal) {
        try {
            normal.get(NORMAL_CONNECT_GRACE.toNanos(), TimeUnit.NANOSECONDS);
            return true;
        } catch (ExecutionException | TimeoutException e) {
            return false;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return true;
        }
    }

    /** HTTPモードのサーバとして問い合わせる. 違えば空. */
    private static Optional<ListedServer> tryHttp(String host) {
        try {
            return Optional.of(SugClientHolder.get().list(host));
        } catch (SugException | IOException | RuntimeException e) {
            LOGGER.debug("{} did not respond as an HTTP mode server: {}", host, e.toString());
            return Optional.empty();
        }
    }

    /** バニラの結果を待ち, 同じ例外を投げる. 検査例外はバニラの表示が変わらない型に包む. */
    private static void awaitNormal(CompletableFuture<Void> normal) throws UnknownHostException {
        try {
            normal.join();
        } catch (CompletionException e) {
            switch (e.getCause()) {
                case UnknownHostException cause -> throw cause;
                case RuntimeException cause -> throw cause;
                case Error cause -> throw cause;
                default -> throw new IllegalStateException(e.getCause());
            }
        }
    }
}
