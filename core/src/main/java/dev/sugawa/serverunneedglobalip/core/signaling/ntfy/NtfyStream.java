package dev.sugawa.serverunneedglobalip.core.signaling.ntfy;

import dev.sugawa.serverunneedglobalip.core.signaling.SignalingException;
import dev.sugawa.serverunneedglobalip.core.signaling.SignalingLimitException;
import java.io.Closeable;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodySubscriber;
import java.net.http.HttpResponse.BodySubscribers;
import java.net.http.HttpResponse.ResponseInfo;
import java.nio.ByteBuffer;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.Flow;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.function.Predicate;

/** Ntfyの応答を1件ずつ読む. 無通信の検出と, 別スレッドからのcloseができる. */
final class NtfyStream implements Closeable {
    /** 成功のステータス. */
    private static final int OK = 200;

    /** 送信制限のステータス. */
    private static final int TOO_MANY_REQUESTS = 429;

    /** 読む側に渡すもの. */
    private sealed interface Signal {}

    /** 届いた本文の一部. */
    private record Data(List<ByteBuffer> buffers) implements Signal {}

    /** 応答の終わり. 正常に終わればfailureは空. */
    private record End(Optional<SignalingException> failure) implements Signal {}

    /** 読む側への受け渡し. 読んだ分だけ次を要求するので溜まらない. */
    private final BlockingQueue<Signal> signals = new LinkedBlockingQueue<>();

    /** 行の組み立て. */
    private final LineBuffer lines = new LineBuffer();

    /** 本文を最後まで受け取ると完了する通信. */
    private final CompletableFuture<HttpResponse<Void>> exchange;

    /** 本文の続きを要求する先. */
    private volatile Flow.Subscription upstream;

    NtfyStream(HttpClient http, HttpRequest request) {
        exchange = http.sendAsync(request, this::receiveBody);
        exchange.whenComplete((response, error) -> signals.add(toEnd(response, error)));
    }

    /** 次の1件を待つ. 応答が終わっていれば空. 読めない行は飛ばす. */
    Optional<NtfyMessage> next(Duration timeout) throws SignalingException {
        long deadline = System.nanoTime() + timeout.toNanos();
        while (true) {
            Optional<String> line = lines.poll();
            if (line.isEmpty()) {
                if (!receive(deadline)) {
                    return Optional.empty();
                }
                continue;
            }
            Optional<NtfyMessage> message = NtfyMessage.parse(line.get());
            if (message.isPresent()) {
                return message;
            }
        }
    }

    /** 応答の終わりまで読み, 条件に合う最後の1件を返す. */
    Optional<NtfyMessage> last(Predicate<NtfyMessage> condition, Duration timeout)
            throws SignalingException {
        Optional<NtfyMessage> last = Optional.empty();
        Optional<NtfyMessage> message = next(timeout);
        while (message.isPresent()) {
            if (condition.test(message.get())) {
                last = message;
            }
            message = next(timeout);
        }
        return last;
    }

    /** 応答が終わったときに呼ぶ処理を登録する. */
    void onEnd(Runnable action) {
        exchange.whenComplete((response, error) -> action.run());
    }

    /** 通信を打ち切り, 待っているスレッドを起こす. */
    @Override
    public void close() {
        exchange.cancel(true);
    }

    /** 本文の続きを受け取る. 応答が終わっていればfalse. */
    private boolean receive(long deadline) throws SignalingException {
        switch (await(deadline)) {
            case Data data -> {
                data.buffers().forEach(lines::append);
                upstream.request(1);
                return true;
            }
            case End end -> {
                if (end.failure().isPresent()) {
                    throw end.failure().get();
                }
                return false;
            }
        }
    }

    /** 期限まで待つ. */
    private Signal await(long deadline) throws SignalingException {
        try {
            Signal signal = signals.poll(deadline - System.nanoTime(), TimeUnit.NANOSECONDS);
            if (signal == null) {
                throw new NtfyTimeoutException("Ntfyからの応答がありません");
            }
            return signal;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new SignalingException("Ntfyの応答待ちが中断されました", e);
        }
    }

    /** 成功した応答の本文だけを受け取る. */
    private BodySubscriber<Void> receiveBody(ResponseInfo info) {
        return info.statusCode() == OK ? new Body() : BodySubscribers.discarding();
    }

    /** 通信の結果を変換する. */
    private static End toEnd(HttpResponse<Void> response, Throwable error) {
        if (error != null) {
            Throwable cause = error instanceof CompletionException ? error.getCause() : error;
            return new End(Optional.of(new SignalingException("Ntfyとの通信に失敗しました: " + cause, cause)));
        }
        return new End(
                switch (response.statusCode()) {
                    case OK -> Optional.empty();
                    case TOO_MANY_REQUESTS ->
                            Optional.of(new SignalingLimitException("Ntfyの送信制限に達しました"));
                    default ->
                            Optional.of(
                                    new SignalingException(
                                            "Ntfyがエラーを返しました: HTTP " + response.statusCode()));
                });
    }

    /** 本文を読む側に渡す. */
    private final class Body implements BodySubscriber<Void> {
        /** 本文の終わり. */
        private final CompletableFuture<Void> end = new CompletableFuture<>();

        /** 本文の終わりを返す. */
        @Override
        public CompletionStage<Void> getBody() {
            return end;
        }

        /** 最初の本文を要求する. */
        @Override
        public void onSubscribe(Flow.Subscription subscription) {
            upstream = subscription;
            subscription.request(1);
        }

        /** 届いた本文を渡す. */
        @Override
        public void onNext(List<ByteBuffer> buffers) {
            signals.add(new Data(buffers));
        }

        /** 途中で切れたことを伝える. */
        @Override
        public void onError(Throwable error) {
            end.completeExceptionally(error);
        }

        /** 本文の終わりを伝える. */
        @Override
        public void onComplete() {
            end.complete(null);
        }
    }
}
