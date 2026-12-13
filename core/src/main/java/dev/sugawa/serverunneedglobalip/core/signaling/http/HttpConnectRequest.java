package dev.sugawa.serverunneedglobalip.core.signaling.http;

import dev.sugawa.serverunneedglobalip.core.signaling.ConnectRequest;
import dev.sugawa.serverunneedglobalip.core.signaling.SignalingException;
import java.net.InetSocketAddress;
import java.time.Duration;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/** {@code POST /connect}で届いた接続要求. 最初に決まった結果だけを, 待っているHTTPの応答に使う. */
final class HttpConnectRequest implements ConnectRequest {
    /** 要求の結果. */
    sealed interface Outcome {}

    /** サーバのアドレスを返す. */
    record Responded(InetSocketAddress server) implements Outcome {}

    /** 混雑か重複か届かないアドレスのため受け付けなかった. */
    record Refused() implements Outcome {}

    /** 返信する前に失敗したか, 期限を過ぎた. */
    record Failed() implements Outcome {}

    /** クライアントが自己申告したアドレス. */
    private final InetSocketAddress client;

    /** 結果. */
    private final CompletableFuture<Outcome> outcome = new CompletableFuture<>();

    HttpConnectRequest(InetSocketAddress client) {
        this.client = client;
    }

    /** クライアントが自己申告したアドレス. */
    @Override
    public InetSocketAddress client() {
        return client;
    }

    /** 待っているHTTPの応答で返す. 期限を過ぎていれば失敗する. */
    @Override
    public void respond(InetSocketAddress server) throws SignalingException {
        if (!outcome.complete(new Responded(server))) {
            throw new SignalingException("HTTPの応答の期限を過ぎたため, 返信できませんでした");
        }
    }

    /** 断りを返す. */
    @Override
    public void refuse() {
        outcome.complete(new Refused());
    }

    /** 失敗を返す. */
    @Override
    public void fail() {
        outcome.complete(new Failed());
    }

    /** 結果が決まるまで, 最長でtimeoutだけ待つ. */
    Outcome await(Duration timeout) {
        try {
            return outcome.get(timeout.toNanos(), TimeUnit.NANOSECONDS);
        } catch (TimeoutException | ExecutionException e) {
            fail();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            fail();
        }
        return outcome.join();
    }
}
