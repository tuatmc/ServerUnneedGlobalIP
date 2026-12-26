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

/**
 * Subscriber that receives a body up to a limit as a UTF-8 string. Aborts and fails when the limit
 * is exceeded. The limit is needed because servers that do not use this signaling are queried too.
 */
final class LimitedBody implements BodySubscriber<String> {
    /** Maximum body size. */
    private final int maxBytes;

    /** Body received so far. */
    private final ByteArrayOutputStream received = new ByteArrayOutputStream();

    /** Result of the body. */
    private final CompletableFuture<String> body = new CompletableFuture<>();

    /** Subscription to cancel when aborting. */
    private Flow.Subscription subscription;

    LimitedBody(int maxBytes) {
        this.maxBytes = maxBytes;
    }

    /** Returns the result of the body. */
    @Override
    public CompletionStage<String> getBody() {
        return body;
    }

    /** Requests everything. Aborted later if the limit is exceeded. */
    @Override
    public void onSubscribe(Flow.Subscription subscription) {
        this.subscription = subscription;
        subscription.request(Long.MAX_VALUE);
    }

    /** Appends the received part. */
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

    /** Reports that the body was cut off. */
    @Override
    public void onError(Throwable error) {
        body.completeExceptionally(error);
    }

    /** Reports the end of the body. */
    @Override
    public void onComplete() {
        body.complete(received.toString(StandardCharsets.UTF_8));
    }
}
