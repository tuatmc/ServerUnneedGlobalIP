package dev.sugawa.serverunneedglobalip.core.signaling.ntfy;

import dev.sugawa.serverunneedglobalip.core.signaling.ConnectRequest;
import dev.sugawa.serverunneedglobalip.core.signaling.Ipv4Endpoint;
import dev.sugawa.serverunneedglobalip.core.signaling.SignalingException;
import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** request通知を購読し続ける. 切れたらつなぎ直す. */
final class RequestSubscription implements Runnable {
    /** request通知のタグ. */
    static final List<String> TAGS = List.of("request");

    /** 購読の開始よりこの秒数以上古いrequestは, 送った側が諦めているので捨てる. */
    private static final long STALE_SECONDS = 30;

    /** ログ. */
    private static final Logger LOGGER = LoggerFactory.getLogger(RequestSubscription.class);

    /** 購読するトピック. */
    private final NtfyTopic topic;

    /** つなぎ直す条件. */
    private final ReconnectPolicy policy;

    /** requestの渡し先. */
    private final Consumer<ConnectRequest> onRequest;

    /** 最近受け取ったidと送信時刻. 重複の除去に使う. */
    private final Map<String, Long> recentIds = new HashMap<>();

    /** 最後に受け取ったid. */
    private String lastId;

    /** これより前に送られたrequestは捨てる. */
    private long oldestAcceptedTime;

    RequestSubscription(
            NtfyTopic topic,
            String sinceId,
            ReconnectPolicy policy,
            Consumer<ConnectRequest> onRequest) {
        this.topic = topic;
        this.lastId = sinceId;
        this.policy = policy;
        this.onRequest = onRequest;
    }

    /** トピックが閉じられるまで購読を繰り返す. */
    @Override
    public void run() {
        Duration delay = Duration.ZERO;
        do {
            long startedAt = System.nanoTime();
            subscribeUntilDisconnected();
            Duration connected = Duration.ofNanos(System.nanoTime() - startedAt);
            delay = delay.isZero() ? policy.minDelay() : policy.nextDelay(delay, connected);
        } while (!awaitClosed(delay));
    }

    /** 切れるまで受信する. */
    private void subscribeUntilDisconnected() {
        try (NtfyStream stream = topic.subscribe(lastId, TAGS)) {
            Duration timeout = NtfyTopic.RESPONSE_TIMEOUT;
            while (true) {
                handle(
                        stream.next(timeout)
                                .orElseThrow(() -> new SignalingException("Ntfyが接続を閉じました")));
                timeout = policy.idleTimeout();
            }
        } catch (SignalingException e) {
            if (!topic.isClosed()) {
                LOGGER.warn("Ntfyの購読が切れたため, つなぎ直します: {}", e.getMessage());
            }
        }
    }

    /** 届いた1件を処理する. */
    private void handle(NtfyMessage message) {
        if (message.isOpen()) {
            oldestAcceptedTime = message.time() - STALE_SECONDS;
        } else if (message.matches(TAGS) && isNew(message)) {
            Ipv4Endpoint.parse(message.body())
                    .ifPresent(client -> dispatch(new NtfyConnectRequest(topic, client)));
        }
    }

    /** 初めて届いた, 古くないrequestか. */
    private boolean isNew(NtfyMessage message) {
        if (message.time() <= oldestAcceptedTime
                || recentIds.putIfAbsent(message.id(), message.time()) != null) {
            return false;
        }
        lastId = message.id();
        recentIds.values().removeIf(time -> time <= message.time() - STALE_SECONDS);
        return true;
    }

    /** 渡した先で失敗しても購読を続ける. */
    private void dispatch(ConnectRequest request) {
        try {
            onRequest.accept(request);
        } catch (RuntimeException e) {
            LOGGER.error("requestの処理に失敗しました", e);
        }
    }

    /** 閉じられるか時間が過ぎるまで待つ. 終わるべきならtrue. */
    private boolean awaitClosed(Duration delay) {
        try {
            return topic.awaitClosed(delay);
        } catch (InterruptedException e) {
            return true;
        }
    }
}
