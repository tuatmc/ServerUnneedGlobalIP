package dev.sugawa.serverunneedglobalip.core.stun;

import dev.sugawa.serverunneedglobalip.core.DaemonThreads;
import dev.sugawa.serverunneedglobalip.core.udp.UdpEndpoint;
import java.net.InetSocketAddress;
import java.time.Duration;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * Checker that determines the NAT type by comparing the responses of two STUN servers. Create one
 * for each {@link UdpEndpoint} and reuse it.
 */
public final class NatChecker {
    /** Time until the first retransmission, as recommended by RFC 8489. */
    private static final Duration INITIAL_RETRANSMIT_TIMEOUT = Duration.ofMillis(500);

    /** Client shared by the two queries. */
    private final StunClient client;

    /** First STUN server. */
    private final String stun1;

    /** Second STUN server. */
    private final String stun2;

    /** Time limit for both queries together, including name resolution. */
    private final Duration timeout;

    /** STUN servers are given as "host:port". */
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

    /**
     * Queries both servers at the same time from the same port, and returns the global IP and port
     * that they agree on.
     */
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

    /**
     * Queries on another thread so that the caller does not wait even if name resolution exceeds
     * the time limit.
     */
    private FutureTask<InetSocketAddress> startQuery(String server, long deadlineNanos) {
        FutureTask<InetSocketAddress> query =
                new FutureTask<>(
                        () -> client.query(StunServerResolver.resolve(server), deadlineNanos));
        DaemonThreads.start("sug-stun-" + server, query);
        return query;
    }

    /** Waits for the result until the deadline. */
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
