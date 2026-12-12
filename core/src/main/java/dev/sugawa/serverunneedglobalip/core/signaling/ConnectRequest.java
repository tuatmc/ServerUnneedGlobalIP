package dev.sugawa.serverunneedglobalip.core.signaling;

import java.net.InetSocketAddress;

/** クライアントからの接続要求. */
public interface ConnectRequest {
    /** クライアントが自己申告したグローバルのアドレス. */
    InetSocketAddress client();

    /** サーバのグローバルのアドレスを返信する. 送信が終わるまでブロックするので, onRequestの中で直接呼んではいけない. */
    void respond(InetSocketAddress server) throws SignalingException;
}
