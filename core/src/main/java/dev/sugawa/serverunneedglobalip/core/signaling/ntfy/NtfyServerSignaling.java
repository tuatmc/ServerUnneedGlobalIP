package dev.sugawa.serverunneedglobalip.core.signaling.ntfy;

import dev.sugawa.serverunneedglobalip.core.signaling.ConnectRequest;
import dev.sugawa.serverunneedglobalip.core.signaling.ServerInfo;
import dev.sugawa.serverunneedglobalip.core.signaling.ServerInfoJson;
import dev.sugawa.serverunneedglobalip.core.signaling.ServerSignaling;
import dev.sugawa.serverunneedglobalip.core.signaling.SignalingException;
import java.net.URI;
import java.net.http.HttpClient;
import java.util.List;
import java.util.function.Consumer;

/** Ntfyを使うサーバ側のシグナリング. */
public final class NtfyServerSignaling implements ServerSignaling {
    /** serverinfo通知のタグ. */
    static final List<String> SERVERINFO_TAGS = List.of("serverinfo");

    /** 通信するトピック. */
    private final NtfyTopic topic;

    /** 購読をつなぎ直す条件. */
    private final ReconnectPolicy policy;

    public NtfyServerSignaling(HttpClient http, URI baseUri, String topic) {
        this(http, baseUri, topic, ReconnectPolicy.DEFAULT);
    }

    NtfyServerSignaling(HttpClient http, URI baseUri, String topic, ReconnectPolicy policy) {
        this.topic = new NtfyTopic(http, baseUri, topic);
        this.policy = policy;
    }

    /** serverinfoを送り, そのidより後のrequestを購読する. */
    @Override
    public void start(ServerInfo info, Consumer<ConnectRequest> onRequest)
            throws SignalingException {
        String id = publishServerInfo(info);
        Runnable subscription = new RequestSubscription(topic, id, policy, onRequest);
        Thread thread = new Thread(subscription, "sug-ntfy-subscription");
        thread.setDaemon(true);
        thread.start();
    }

    /** serverinfoを送る. */
    @Override
    public void publish(ServerInfo info) throws SignalingException {
        publishServerInfo(info);
    }

    /** 購読と実行中の送信をやめる. */
    @Override
    public void close() {
        topic.close();
    }

    /** serverinfoを送り, idを返す. */
    private String publishServerInfo(ServerInfo info) throws SignalingException {
        return topic.publish(SERVERINFO_TAGS, ServerInfoJson.encode(info));
    }
}
