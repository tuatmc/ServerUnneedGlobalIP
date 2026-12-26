package dev.sugawa.serverunneedglobalip.core.stun;

import dev.sugawa.serverunneedglobalip.core.LogText;
import dev.sugawa.serverunneedglobalip.core.udp.DatagramHandler;
import dev.sugawa.serverunneedglobalip.core.udp.UdpEndpoint;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.ByteBuffer;
import java.nio.channels.ClosedChannelException;
import java.time.Duration;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * Client that sends Binding requests and matches the responses by transaction ID. Several queries
 * can run at the same time.
 */
final class StunClient implements DatagramHandler {
    /** Logger. */
    private static final Logger LOGGER = LogManager.getLogger(StunClient.class);

    /** Socket used to send requests. */
    private final UdpEndpoint endpoint;

    /** Time until the first retransmission. Doubled on every retransmission. */
    private final Duration initialRetransmitTimeout;

    /** Queries waiting for a response. */
    private final Map<TransactionId, Query> queries = new ConcurrentHashMap<>();

    StunClient(UdpEndpoint endpoint, Duration initialRetransmitTimeout) {
        this.endpoint = endpoint;
        this.initialRetransmitTimeout = initialRetransmitTimeout;
    }

    /** Accepts only responses that come from the queried server. */
    @Override
    public boolean handle(InetSocketAddress from, ByteBuffer data) {
        Optional<StunResponse> response = StunCodec.decodeResponse(data);
        if (!response.isPresent()) {
            return false;
        }
        Query query = queries.get(response.get().transactionId());
        if (query == null || !query.server.equals(from)) {
            return false;
        }
        query.responses.offer(response.get());
        return true;
    }

    /** Queries the global address, and waits until the deadline while retransmitting. */
    InetSocketAddress query(InetSocketAddress server, long deadlineNanos)
            throws StunConnectionFaildException, InterruptedException {
        TransactionId id = TransactionId.random();
        Query query = new Query(server);
        queries.put(id, query);
        try {
            return exchange(query, StunCodec.encodeRequest(id), deadlineNanos)
                    .mappedAddress()
                    .orElseThrow(() ->
                            new StunConnectionFaildException(
                                    "No address in the response from the STUN server: " + server));
        } finally {
            queries.remove(id);
        }
    }

    /** Sends the request at doubling intervals until a response arrives. */
    private StunResponse exchange(Query query, ByteBuffer request, long deadlineNanos)
            throws StunConnectionFaildException, InterruptedException {
        long interval = initialRetransmitTimeout.toNanos();
        long remaining = deadlineNanos - System.nanoTime();
        while (remaining > 0) {
            try {
                endpoint.send(request.duplicate(), query.server);
            } catch (ClosedChannelException e) {
                throw new StunConnectionFaildException("The UDP socket is closed", e);
            } catch (IOException e) {
                LOGGER.warn("Failed to send the STUN request: {}", LogText.of(query.server), e);
            }
            StunResponse response =
                    query.responses.poll(Math.min(interval, remaining), TimeUnit.NANOSECONDS);
            if (response != null) {
                return response;
            }
            interval *= 2;
            remaining = deadlineNanos - System.nanoTime();
        }
        throw new StunConnectionFaildException("No response from the STUN server: " + query.server);
    }

    /** Query waiting for a response. */
    private static final class Query {
        /** Queried server. */
        private final InetSocketAddress server;

        /** Received response. Holds only the first one. */
        private final BlockingQueue<StunResponse> responses = new ArrayBlockingQueue<>(1);

        Query(InetSocketAddress server) {
            this.server = server;
        }
    }
}
