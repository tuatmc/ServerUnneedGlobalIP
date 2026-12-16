package dev.sugawa.serverunneedglobalip.core.session;

import dev.sugawa.serverunneedglobalip.core.packet.Packet;
import dev.sugawa.serverunneedglobalip.core.udp.UdpEndpoint;
import java.io.Closeable;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ScheduledExecutorService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** 1人の相手との接続. {@link #onClose}と{@link #peer}以外の公開メソッドはTCPの中継が使う. */
public final class Session {
    /** ロガー. */
    private static final Logger LOGGER = LoggerFactory.getLogger(Session.class);

    /** 相手のUDPのアドレス. */
    private final InetSocketAddress peer;

    /** HELLOとデータの状態. */
    private final SessionStream stream;

    /** 期限の処理と送信. */
    private final SessionPump pump;

    /** 破棄するときに消す登録. */
    private final SessionRegistry registry;

    /** 破棄後に呼ぶ処理. 破棄したらnull. */
    private List<Runnable> closeListeners = new ArrayList<>();

    Session(
            InetSocketAddress peer,
            SessionStream stream,
            SessionRegistry registry,
            UdpEndpoint endpoint,
            ScheduledExecutorService timer) {
        this.peer = peer;
        this.stream = stream;
        this.registry = registry;
        pump = new SessionPump(timer, endpoint, peer, stream, this::releaseInNewThread);
    }

    /** 相手の実際の送信元アドレス. */
    public InetSocketAddress peer() {
        return peer;
    }

    /** 破棄後に1回, ロックの外で呼ぶ処理を加える. 破棄済みならすぐ呼ぶ. */
    public void onClose(Runnable listener) {
        synchronized (this) {
            if (closeListeners != null) {
                closeListeners.add(listener);
                return;
            }
        }
        listener.run();
    }

    /** HELLOを送り, 確立か失敗まで待つ. */
    void establish() throws HelloTimeoutException, IOException {
        pump.request();
        stream.awaitEstablished();
    }

    /** 受信スレッドから, 届いたパケットを渡す. */
    void receive(Packet packet) {
        stream.receive(packet);
        pump.request();
    }

    /** 中継するTCP接続を結びつける. {@link #finish}の後ならfalse. trueなら最後に{@link #release}を呼ぶ. */
    public boolean attach(Closeable tcp) {
        return stream.attach(tcp);
    }

    /** データを送る. 未ACKが上限に達している間は待つ. 渡した後は書き換えない. */
    public void write(ByteBuffer data) {
        stream.write(data);
        pump.request();
    }

    /** 受信したデータを待って取り出す. 切断が済んで残りも無ければ空. */
    public Optional<ByteBuffer> read() {
        return stream.read();
    }

    /** 送信を終えて切断を始める. 2回目以降は無視する. */
    public void finish() {
        stream.finish();
        pump.request();
    }

    /** TCP接続が無ければ送信を終える. あればfalseを返し, 何もしない. */
    boolean finishUnlessAttached() {
        boolean finished = stream.finishUnlessAttached();
        pump.request();
        return finished;
    }

    /** 結びつけたTCP接続を閉じ, 読み書きで止まっているスレッドを終わらせる. */
    void closeTcp() {
        Optional<Closeable> tcp = stream.attached();
        if (tcp.isEmpty()) {
            return;
        }
        try {
            tcp.get().close();
        } catch (IOException e) {
            LOGGER.warn("Failed to close the TCP connection", e);
        }
    }

    /** TCPを閉じた後に呼ぶ. 登録を消して{@link #onClose}の処理を呼ぶ. 2回目以降は無視する. */
    public void release() {
        List<Runnable> listeners;
        synchronized (this) {
            if (closeListeners == null) {
                return;
            }
            listeners = closeListeners;
            closeListeners = null;
        }
        warnIfIncomplete();
        registry.remove(this);
        listeners.forEach(this::runSafely);
    }

    /** 呼ばれた側が他のセッションの終了を待ってもタイマーが止まらないように, 別のスレッドで破棄する. */
    private void releaseInNewThread() {
        Thread.ofPlatform().name("sug-session-release").daemon().start(this::release);
    }

    /** 届かなかったデータがあれば警告する. */
    private void warnIfIncomplete() {
        if (stream.missingBytes() > 0) {
            LOGGER.warn("Disconnected with the last {} bytes not received", stream.missingBytes());
        }
        if (stream.stalled()) {
            LOGGER.warn("Disconnected because the peer is not responding");
        }
    }

    /** 1つの失敗で残りの処理を止めない. */
    private void runSafely(Runnable listener) {
        try {
            listener.run();
        } catch (RuntimeException e) {
            LOGGER.error("Failed to run a handler after the disconnection", e);
        }
    }
}
