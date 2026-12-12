package dev.sugawa.serverunneedglobalip.core.signaling;

import java.io.Closeable;
import java.net.InetSocketAddress;
import java.time.Duration;

/** クライアント側のシグナリング. */
public interface ClientSignaling extends Closeable {
    /** 最新のサーバの情報を取得する. */
    ServerInfo fetchServerInfo() throws SignalingException;

    /** 自分のアドレスを送り, サーバのアドレスが返るまで待つ. */
    InetSocketAddress request(InetSocketAddress self, Duration timeout) throws SignalingException;

    /** 実行中の通信を打ち切る. */
    @Override
    void close();
}
