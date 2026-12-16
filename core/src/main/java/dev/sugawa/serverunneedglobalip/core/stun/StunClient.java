package dev.sugawa.serverunneedglobalip.core.stun;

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
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Binding要求を送り, 応答をtransaction IDで対応づける. 同時に複数の問い合わせができる. */
final class StunClient implements DatagramHandler {
    /** ロガー. */
    private static final Logger LOGGER = LoggerFactory.getLogger(StunClient.class);

    /** 要求の送信に使うソケット. */
    private final UdpEndpoint endpoint;

    /** 最初の再送までの時間. 再送のたびに倍にする. */
    private final Duration initialRetransmitTimeout;

    /** 応答を待っている問い合わせ. */
    private final Map<TransactionId, Query> queries = new ConcurrentHashMap<>();

    StunClient(UdpEndpoint endpoint, Duration initialRetransmitTimeout) {
        this.endpoint = endpoint;
        this.initialRetransmitTimeout = initialRetransmitTimeout;
    }

    /** 問い合わせ先が一致する応答だけを受け取る. */
    @Override
    public boolean handle(InetSocketAddress from, ByteBuffer data) {
        Optional<StunResponse> response = StunCodec.decodeResponse(data);
        if (response.isEmpty()) {
            return false;
        }
        Query query = queries.get(response.get().transactionId());
        if (query == null || !query.server().equals(from)) {
            return false;
        }
        query.responses().offer(response.get());
        return true;
    }

    /** グローバルアドレスを問い合わせ, 期限まで再送しながら待つ. */
    InetSocketAddress query(InetSocketAddress server, long deadlineNanos)
            throws StunConnectionFaildException, InterruptedException {
        TransactionId id = TransactionId.random();
        Query query = new Query(server, new ArrayBlockingQueue<>(1));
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

    /** 応答が来るまで間隔を倍にしながら送る. */
    private StunResponse exchange(Query query, ByteBuffer request, long deadlineNanos)
            throws StunConnectionFaildException, InterruptedException {
        long interval = initialRetransmitTimeout.toNanos();
        long remaining = deadlineNanos - System.nanoTime();
        while (remaining > 0) {
            try {
                endpoint.send(request.duplicate(), query.server());
            } catch (ClosedChannelException e) {
                throw new StunConnectionFaildException("The UDP socket is closed", e);
            } catch (IOException e) {
                LOGGER.warn("Failed to send the STUN request: {}", query.server(), e);
            }
            StunResponse response =
                    query.responses().poll(Math.min(interval, remaining), TimeUnit.NANOSECONDS);
            if (response != null) {
                return response;
            }
            interval *= 2;
            remaining = deadlineNanos - System.nanoTime();
        }
        throw new StunConnectionFaildException(
                "No response from the STUN server: " + query.server());
    }

    /**
     * 応答を待っている問い合わせ.
     *
     * @param server 問い合わせ先
     * @param responses 届いた応答. 最初の1つだけ入る
     */
    private record Query(InetSocketAddress server, BlockingQueue<StunResponse> responses) {}
}
