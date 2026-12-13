package dev.sugawa.serverunneedglobalip.core.signaling;

import java.net.InetSocketAddress;

/** クライアントからの接続要求. */
public interface ConnectRequest {
    /** クライアントが自己申告したグローバルのアドレス. */
    InetSocketAddress client();

    /** サーバのグローバルのアドレスを返信する. 送信が終わるまでブロックするので, onRequestの中で直接呼んではいけない. */
    void respond(InetSocketAddress server) throws SignalingException;

    /** 混雑か重複か届かないアドレスのため受け付けなかった. 返信を待つ方式では断りを返す. ブロックしない. */
    default void refuse() {}

    /** 返信する前に失敗した. 返信を待つ方式では失敗を返す. 返信した後は何もしない. ブロックしない. */
    default void fail() {}
}
