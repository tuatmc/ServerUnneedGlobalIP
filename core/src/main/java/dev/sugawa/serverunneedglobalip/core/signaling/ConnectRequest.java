package dev.sugawa.serverunneedglobalip.core.signaling;

import java.net.InetSocketAddress;

/** クライアントからの接続要求. */
public interface ConnectRequest {
    /** クライアントが自己申告したグローバルのアドレス. */
    InetSocketAddress client();

    /** サーバのグローバルのアドレスを返信する. */
    void respond(InetSocketAddress server) throws SignalingException;
}
