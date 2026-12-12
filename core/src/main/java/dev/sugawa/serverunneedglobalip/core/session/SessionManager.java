package dev.sugawa.serverunneedglobalip.core.session;

import dev.sugawa.serverunneedglobalip.core.packet.InvalidPacketException;
import dev.sugawa.serverunneedglobalip.core.packet.PacketCodec;
import dev.sugawa.serverunneedglobalip.core.stream.ReliableStream;
import dev.sugawa.serverunneedglobalip.core.stream.StreamConfig;
import dev.sugawa.serverunneedglobalip.core.udp.DatagramHandler;
import dev.sugawa.serverunneedglobalip.core.udp.LocalRoute;
import dev.sugawa.serverunneedglobalip.core.udp.UdpEndpoint;
import java.io.Closeable;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.ByteBuffer;
import java.util.Optional;
import java.util.concurrent.ScheduledThreadPoolExecutor;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

/** 1つのUDPポートを使う全セッションを管理する. */
public final class SessionManager implements DatagramHandler, Closeable {
    /** プローブしないときの, 経路によらず届くとみなすpayloadの大きさ. */
    private static final int SAFE_PAYLOAD_SIZE = 1200;

    /** 想定するMTUの上限. */
    private static final int MAX_MTU = 1500;

    /** IP, UDP, sugのヘッダの合計. */
    private static final int HEADER_SIZE = 40;

    /** {@link #close}で待つ上限を再送タイムアウトの何倍にするか. EOFに1倍, 切断に5倍, 残りはTCPへの書き込み. */
    private static final int CLOSE_LIMIT_FACTOR = 8;

    /** 送受信に使うソケット. */
    private final UdpEndpoint endpoint;

    /** 設定. */
    private final SessionConfig config;

    /** 全セッションの期限の処理と送信を行うタイマー. */
    private final ScheduledThreadPoolExecutor timer;

    /** 今あるセッション. */
    private final SessionRegistry registry = new SessionRegistry();

    /** ソケットに自身を登録して受信を始める. */
    public SessionManager(UdpEndpoint endpoint, SessionConfig config) {
        this.endpoint = endpoint;
        this.config = config;
        timer = createTimer();
        endpoint.addHandler(this);
    }

    /** 止めた後の予約を捨てるタイマーを作る. */
    private static ScheduledThreadPoolExecutor createTimer() {
        ScheduledThreadPoolExecutor timer =
                new ScheduledThreadPoolExecutor(
                        1,
                        Thread.ofPlatform().name("sug-session-timer").daemon().factory(),
                        new ThreadPoolExecutor.DiscardPolicy());
        timer.setRemoveOnCancelPolicy(true);
        timer.setExecuteExistingDelayedTasksAfterShutdownPolicy(false);
        return timer;
    }

    /** 登録の無い相手からのパケットと不正なパケットは捨てる. */
    @Override
    public boolean handle(InetSocketAddress from, ByteBuffer data) {
        Optional<Session> session = registry.find(from);
        if (session.isEmpty()) {
            return false;
        }
        try {
            session.get().receive(PacketCodec.decode(data));
            return true;
        } catch (InvalidPacketException e) {
            return false;
        }
    }

    /** 相手と確立するまで待つ. 同じ相手のセッションがあれば, それを残してIOExceptionを投げる. */
    public Session connect(InetSocketAddress peer, Role role)
            throws HelloTimeoutException, IOException {
        Session session = createSession(peer, role);
        registry.add(session);
        try {
            session.establish();
            return session;
        } catch (HelloTimeoutException | IOException e) {
            registry.remove(session);
            throw e;
        }
    }

    /** 確立前のセッションを作る. */
    private Session createSession(InetSocketAddress peer, Role role) throws IOException {
        StreamConfig streamConfig =
                new StreamConfig(
                        config.retransmitTimeout(), config.ackDelay(), maxPayloadSize(peer));
        HelloHandshake handshake =
                new HelloHandshake(
                        role, config.helloTimeout(), config.helloCount(), System.nanoTime());
        SessionStream stream = new SessionStream(handshake, new ReliableStream(streamConfig));
        return new Session(peer, stream, registry, endpoint, timer);
    }

    /** 相手への経路で送れるpayloadの最大の大きさ. */
    private int maxPayloadSize(InetSocketAddress peer) throws IOException {
        int mtu = Math.min(LocalRoute.to(peer).mtu(), MAX_MTU);
        return endpoint.dontFragment() ? mtu - HEADER_SIZE : SAFE_PAYLOAD_SIZE;
    }

    /** 新しいセッションを断り, 残りを送り終えるまで待つ. 上限を過ぎたらTCP接続を閉じる. ソケットは閉じない. */
    @Override
    public void close() {
        registry.close();
        registry.all().forEach(this::finishAfterEof);
        registry.awaitEmpty(config.retransmitTimeout().multipliedBy(CLOSE_LIMIT_FACTOR));
        registry.all().forEach(Session::closeTcp);
        registry.awaitEmpty(config.retransmitTimeout());
        timer.shutdown();
    }

    /** TCP接続があれば, 読み残しを送れるようにEOFを待ってから送信を終える. */
    private void finishAfterEof(Session session) {
        if (!session.finishUnlessAttached()) {
            timer.schedule(
                    session::finish, config.retransmitTimeout().toNanos(), TimeUnit.NANOSECONDS);
        }
    }
}
