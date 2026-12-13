package dev.sugawa.serverunneedglobalip.core.signaling.http;

import com.sun.net.httpserver.HttpServer;
import dev.sugawa.serverunneedglobalip.core.signaling.ConnectRequest;
import dev.sugawa.serverunneedglobalip.core.signaling.ServerInfo;
import dev.sugawa.serverunneedglobalip.core.signaling.ServerSignaling;
import dev.sugawa.serverunneedglobalip.core.signaling.SignalingException;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.time.Duration;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;

/** HTTPモードのサーバ側のシグナリング. 127.0.0.1だけで待ち受ける. Ntfyには何も送らない. */
public final class HttpServerSignaling implements ServerSignaling {
    /** 応答に使うスレッドの数. 接続要求は応答まで最長でresponseTimeoutかかる. */
    private static final int HANDLER_THREADS = 32;

    /** 待ち受けるアドレス. */
    private final InetSocketAddress address;

    /** 接続要求の応答を待つ時間. */
    private final Duration responseTimeout;

    /** 接続要求の数の制限. */
    private final RequestRateLimit rateLimit;

    /** serverinfoの応答. */
    private final ServerInfoHandler serverInfo = new ServerInfoHandler();

    /** 待ち受け. 始める前と閉じた後はnull. */
    private HttpServer server;

    /** 接続要求の応答. 始める前はnull. */
    private ConnectHandler connect;

    /** 応答のスレッド. 始める前はnull. */
    private ExecutorService handlers;

    /** 閉じたか. */
    private boolean closed;

    /** responseTimeoutはサーバのSTUNの制限時間より長くする. */
    public HttpServerSignaling(int port, Duration responseTimeout) {
        this(port, responseTimeout, RequestRateLimit.standard());
    }

    HttpServerSignaling(int port, Duration responseTimeout, RequestRateLimit rateLimit) {
        this.address = new InetSocketAddress("127.0.0.1", port);
        this.responseTimeout = responseTimeout;
        this.rateLimit = rateLimit;
    }

    /** 待ち受けを始める. */
    @Override
    public synchronized void start(ServerInfo info, Consumer<ConnectRequest> onRequest)
            throws SignalingException {
        if (closed || server != null) {
            throw new SignalingException("HTTPの待ち受けは既に閉じたか, 始めています");
        }
        serverInfo.update(info);
        connect = new ConnectHandler(onRequest, rateLimit, responseTimeout);
        handlers =
                Executors.newFixedThreadPool(
                        HANDLER_THREADS,
                        Thread.ofPlatform().name("sug-http-", 0).daemon().factory());
        server = bind();
        server.createContext(ServerInfoHandler.PATH, serverInfo);
        server.createContext(ConnectHandler.PATH, connect);
        server.setExecutor(handlers);
        server.start();
    }

    /** 返すserverinfoを変える. */
    @Override
    public void publish(ServerInfo info) throws SignalingException {
        serverInfo.update(info);
    }

    /** 実際に待ち受けているアドレス. 始める前は設定の値. */
    public synchronized InetSocketAddress address() {
        return server == null ? address : server.getAddress();
    }

    /** 待っている接続要求に失敗を返し, 待ち受けをやめる. 応答のスレッドの終了は待たない. */
    @Override
    public synchronized void close() {
        closed = true;
        if (server == null) {
            return;
        }
        connect.failAll();
        server.stop(0);
        handlers.shutdown();
        server = null;
    }

    /** 待ち受けを用意する. 失敗したら応答のスレッドも止める. */
    private HttpServer bind() throws HttpPortUnavailableException {
        try {
            return HttpServer.create(address, 0);
        } catch (IOException e) {
            handlers.shutdown();
            throw new HttpPortUnavailableException(
                    "HTTP_PORT (" + address.getPort() + ") で待ち受けられません: " + e.getMessage(), e);
        }
    }
}
