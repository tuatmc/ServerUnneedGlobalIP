package dev.sugawa.serverunneedglobalip.core.stun;

import dev.sugawa.serverunneedglobalip.core.udp.UdpEndpoint;
import java.net.InetSocketAddress;
import java.time.Duration;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/** 2つのSTUNサーバの応答を比べてNATを判定する. {@link UdpEndpoint}ごとに1つ作って使い回す. */
public final class NatChecker {
    /** RFC 8489が推奨する最初の再送までの時間. */
    private static final Duration INITIAL_RETRANSMIT_TIMEOUT = Duration.ofMillis(500);

    /** 2つの問い合わせで共用するクライアント. */
    private final StunClient client;

    /** 1つ目のSTUNサーバ. */
    private final String stun1;

    /** 2つ目のSTUNサーバ. */
    private final String stun2;

    /** 名前解決を含む, 2つ合わせた制限時間. */
    private final Duration timeout;

    /** STUNサーバは"ホスト:ポート"で渡す. */
    public NatChecker(UdpEndpoint endpoint, String stun1, String stun2, Duration timeout) {
        this(endpoint, stun1, stun2, timeout, INITIAL_RETRANSMIT_TIMEOUT);
    }

    NatChecker(
            UdpEndpoint endpoint,
            String stun1,
            String stun2,
            Duration timeout,
            Duration initialRetransmitTimeout) {
        this.client = new StunClient(endpoint, initialRetransmitTimeout);
        this.stun1 = stun1;
        this.stun2 = stun2;
        this.timeout = timeout;
        endpoint.addHandler(client);
    }

    /** 同じポートから2つに同時に問い合わせ, 一致したグローバルのIPとポートを返す. */
    public InetSocketAddress check() throws StunConnectionFaildException, UnSupportedNATException {
        long deadlineNanos = System.nanoTime() + timeout.toNanos();
        FutureTask<InetSocketAddress> query1 = startQuery(stun1, deadlineNanos);
        FutureTask<InetSocketAddress> query2 = startQuery(stun2, deadlineNanos);
        InetSocketAddress address1 = await(query1, stun1, deadlineNanos);
        InetSocketAddress address2 = await(query2, stun2, deadlineNanos);
        if (!address1.equals(address2)) {
            throw new UnSupportedNATException("Symmetric NAT is not supported");
        }
        return address1;
    }

    /** 名前解決が制限時間を超えても呼び出し側が待たないように, 別のスレッドで問い合わせる. */
    private FutureTask<InetSocketAddress> startQuery(String server, long deadlineNanos) {
        FutureTask<InetSocketAddress> query =
                new FutureTask<>(
                        () -> client.query(StunServerResolver.resolve(server), deadlineNanos));
        Thread.ofPlatform().name("sug-stun-" + server).daemon().start(query);
        return query;
    }

    /** 期限まで結果を待つ. */
    private static InetSocketAddress await(
            FutureTask<InetSocketAddress> query, String server, long deadlineNanos)
            throws StunConnectionFaildException {
        try {
            return query.get(deadlineNanos - System.nanoTime(), TimeUnit.NANOSECONDS);
        } catch (ExecutionException e) {
            throw new StunConnectionFaildException(e.getCause().getMessage(), e.getCause());
        } catch (TimeoutException e) {
            throw new StunConnectionFaildException("STUN did not finish in time: " + server, e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new StunConnectionFaildException(
                    "Waiting for STUN was interrupted: " + server, e);
        }
    }
}
