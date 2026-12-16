package dev.sugawa.serverunneedglobalip.core.signaling.http;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.http.HttpResponse.BodySubscriber;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.Flow;

/** 上限までの本文をUTF-8の文字列で受け取る. 超えたら打ち切って失敗する. HTTPモードでないサーバも問い合わせるため. */
final class LimitedBody implements BodySubscriber<String> {
    /** 本文の上限. */
    private final int maxBytes;

    /** 届いた本文. */
    private final ByteArrayOutputStream received = new ByteArrayOutputStream();

    /** 本文の結果. */
    private final CompletableFuture<String> body = new CompletableFuture<>();

    /** 打ち切る先. */
    private Flow.Subscription subscription;

    LimitedBody(int maxBytes) {
        this.maxBytes = maxBytes;
    }

    /** 本文の結果を返す. */
    @Override
    public CompletionStage<String> getBody() {
        return body;
    }

    /** すべて要求する. 上限を超えたら打ち切る. */
    @Override
    public void onSubscribe(Flow.Subscription subscription) {
        this.subscription = subscription;
        subscription.request(Long.MAX_VALUE);
    }

    /** 届いた分を足す. */
    @Override
    public void onNext(List<ByteBuffer> buffers) {
        for (ByteBuffer buffer : buffers) {
            if (body.isDone()) {
                return;
            }
            if (received.size() + buffer.remaining() > maxBytes) {
                subscription.cancel();
                body.completeExceptionally(
                        new IOException("The response body exceeds " + maxBytes + " bytes"));
                return;
            }
            byte[] bytes = new byte[buffer.remaining()];
            buffer.get(bytes);
            received.writeBytes(bytes);
        }
    }

    /** 途中で切れたことを伝える. */
    @Override
    public void onError(Throwable error) {
        body.completeExceptionally(error);
    }

    /** 本文の終わりを伝える. */
    @Override
    public void onComplete() {
        body.complete(received.toString(StandardCharsets.UTF_8));
    }
}
