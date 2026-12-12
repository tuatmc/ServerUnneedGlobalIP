package dev.sugawa.serverunneedglobalip.core.signaling;

import java.io.Closeable;
import java.util.function.Consumer;

/** サーバ側のシグナリング. */
public interface ServerSignaling extends Closeable {
    /** サーバの情報を公開し, 接続要求を待ち始める. onRequestは受信スレッドで呼ぶので, ブロックしてはいけない. */
    void start(ServerInfo info, Consumer<ConnectRequest> onRequest) throws SignalingException;

    /** サーバの情報を公開し直す. */
    void publish(ServerInfo info) throws SignalingException;

    /** 接続要求を待つのをやめる. */
    @Override
    void close();
}
