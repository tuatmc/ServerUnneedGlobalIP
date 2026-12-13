package dev.sugawa.serverunneedglobalip.core.signaling.ntfy;

import dev.sugawa.serverunneedglobalip.core.signaling.ConnectRequest;
import dev.sugawa.serverunneedglobalip.core.signaling.Ipv4Endpoint;
import dev.sugawa.serverunneedglobalip.core.signaling.SignalingException;
import java.net.InetSocketAddress;
import java.util.List;

/**
 * Ntfyで届いた接続要求.
 *
 * @param topic 返信先
 * @param client クライアントのアドレス
 */
record NtfyConnectRequest(NtfyTopic topic, InetSocketAddress client) implements ConnectRequest {
    /** 指定したクライアントへの返信に付けるタグ. */
    static List<String> responseTags(InetSocketAddress client) {
        return List.of("response", Ipv4Endpoint.format(client));
    }

    /** response通知を送る. */
    @Override
    public void respond(InetSocketAddress server) throws SignalingException {
        topic.publish(responseTags(client), Ipv4Endpoint.format(server));
    }
}
