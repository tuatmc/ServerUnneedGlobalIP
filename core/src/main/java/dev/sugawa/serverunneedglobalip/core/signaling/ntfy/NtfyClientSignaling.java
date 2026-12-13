package dev.sugawa.serverunneedglobalip.core.signaling.ntfy;

import dev.sugawa.serverunneedglobalip.core.signaling.ClientSignaling;
import dev.sugawa.serverunneedglobalip.core.signaling.Ipv4Endpoint;
import dev.sugawa.serverunneedglobalip.core.signaling.ResponseTimeoutException;
import dev.sugawa.serverunneedglobalip.core.signaling.ServerInfo;
import dev.sugawa.serverunneedglobalip.core.signaling.ServerInfoJson;
import dev.sugawa.serverunneedglobalip.core.signaling.ServerInfoNotFoundException;
import dev.sugawa.serverunneedglobalip.core.signaling.SignalingException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.time.Duration;
import java.util.List;
import java.util.Optional;

/** Ntfyを使うクライアント側のシグナリング. */
public final class NtfyClientSignaling implements ClientSignaling {
    /** 通信するトピック. */
    private final NtfyTopic topic;

    public NtfyClientSignaling(HttpClient http, URI baseUri, String topic) {
        this.topic = new NtfyTopic(http, baseUri, topic);
    }

    /** 最新のserverinfoを取得する. */
    @Override
    public ServerInfo fetchServerInfo() throws SignalingException {
        NtfyMessage message =
                topic.fetchLatest(NtfyServerSignaling.SERVERINFO_TAGS)
                        .orElseThrow(() -> new ServerInfoNotFoundException("serverinfoがありません"));
        return ServerInfoJson.decode(message.body());
    }

    /** requestを送り, そのidより後のresponseを待つ. */
    @Override
    public InetSocketAddress request(InetSocketAddress self, Duration timeout)
            throws SignalingException {
        String id = topic.publish(RequestSubscription.TAGS, Ipv4Endpoint.format(self));
        List<String> tags = NtfyConnectRequest.responseTags(self);
        try (NtfyStream stream = topic.subscribe(id, tags)) {
            return awaitResponse(stream, tags, System.nanoTime() + timeout.toNanos());
        } catch (NtfyTimeoutException e) {
            throw new ResponseTimeoutException("サーバからのresponseがありません");
        }
    }

    /** 実行中の通信を打ち切る. */
    @Override
    public void close() {
        topic.close();
    }

    /** 正しいアドレスが書かれたresponseを待つ. */
    private static InetSocketAddress awaitResponse(
            NtfyStream stream, List<String> tags, long deadline) throws SignalingException {
        while (true) {
            NtfyMessage message =
                    stream.next(Duration.ofNanos(deadline - System.nanoTime()))
                            .orElseThrow(() -> new SignalingException("Ntfyが接続を閉じました"));
            Optional<InetSocketAddress> server =
                    message.matches(tags) ? Ipv4Endpoint.parse(message.body()) : Optional.empty();
            if (server.isPresent()) {
                return server.get();
            }
        }
    }
}
