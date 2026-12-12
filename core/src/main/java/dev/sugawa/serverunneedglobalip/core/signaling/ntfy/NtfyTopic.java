package dev.sugawa.serverunneedglobalip.core.signaling.ntfy;

import dev.sugawa.serverunneedglobalip.core.signaling.SignalingException;
import java.io.Closeable;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpRequest.BodyPublishers;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/** 1つのトピックへの送信と購読. */
final class NtfyTopic implements Closeable {
    /** Ntfyの応答を待つ時間. */
    static final Duration RESPONSE_TIMEOUT = Duration.ofSeconds(10);

    /** 他の用途のトピックと区別するプレフィックス. */
    private static final String PREFIX = "serverunneedglobalip-";

    /** HTTPクライアント. */
    private final HttpClient http;

    /** トピックのURL. */
    private final String url;

    /** 終わっていない通信. */
    private final Set<NtfyStream> streams = ConcurrentHashMap.newKeySet();

    /** 閉じると0になる. */
    private final CountDownLatch closed = new CountDownLatch(1);

    NtfyTopic(HttpClient http, URI baseUri, String topic) {
        this.http = http;
        this.url = baseUri.toString().replaceAll("/+$", "") + "/" + encode(PREFIX + topic);
    }

    /** 送信し, 付けられたidを返す. */
    String publish(List<String> tags, String body) throws SignalingException {
        HttpRequest request =
                request(url)
                        .header("Title", NtfyMessage.TITLE)
                        .header("Tags", String.join(",", tags))
                        .POST(BodyPublishers.ofString(body))
                        .build();
        try (NtfyStream stream = open(request)) {
            return stream.last(message -> true, RESPONSE_TIMEOUT)
                    .orElseThrow(() -> new SignalingException("Ntfyの送信結果を読めません"))
                    .id();
        }
    }

    /** キャッシュにある最新の1件を取得する. */
    Optional<NtfyMessage> fetchLatest(List<String> tags) throws SignalingException {
        try (NtfyStream stream = open(get("poll=1&since=all", tags))) {
            return stream.last(message -> message.matches(tags), RESPONSE_TIMEOUT);
        }
    }

    /** 指定したidより後を購読する. 同じ秒の古いものも届くことがある. */
    NtfyStream subscribe(String sinceId, List<String> tags) {
        return open(get("since=" + encode(sinceId), tags));
    }

    /** 実行中の通信をすべて打ち切る. */
    @Override
    public void close() {
        closed.countDown();
        streams.forEach(NtfyStream::close);
    }

    /** 閉じたか. */
    boolean isClosed() {
        return closed.getCount() == 0;
    }

    /** 閉じられるか時間が過ぎるまで待つ. 閉じていればtrue. */
    boolean awaitClosed(Duration timeout) throws InterruptedException {
        return closed.await(timeout.toNanos(), TimeUnit.NANOSECONDS);
    }

    /** リクエストを作り始める. HTTP/2は切った後も死んだ接続を使い回すので, HTTP/1.1にする. */
    private static HttpRequest.Builder request(String url) {
        return HttpRequest.newBuilder(URI.create(url)).version(HttpClient.Version.HTTP_1_1);
    }

    /** 受信のリクエストを作る. */
    private HttpRequest get(String query, List<String> tags) {
        String filter = "&title=" + NtfyMessage.TITLE + "&tags=" + encode(String.join(",", tags));
        return request(url + "/json?" + query + filter).build();
    }

    /** 通信を始める. */
    private NtfyStream open(HttpRequest request) {
        NtfyStream stream = new NtfyStream(http, request);
        streams.add(stream);
        stream.onEnd(() -> streams.remove(stream));
        if (isClosed()) {
            stream.close();
        }
        return stream;
    }

    /** URLに入れられる形にする. */
    private static String encode(String text) {
        return URLEncoder.encode(text, StandardCharsets.UTF_8);
    }
}
