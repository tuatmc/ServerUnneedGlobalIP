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

/** Manages all sessions that use one UDP port. */
public final class SessionManager implements DatagramHandler, Closeable {
    /** Payload size used without probing, which is assumed to get through on any route. */
    private static final int SAFE_PAYLOAD_SIZE = 1200;

    /** Upper limit of the assumed MTU. */
    private static final int MAX_MTU = 1500;

    /** Total size of the IP, UDP and sug headers. */
    private static final int HEADER_SIZE = 40;

    /**
     * Maximum wait in {@link #close} as a multiple of the retransmission timeout. EOF takes 1, the
     * disconnection takes 5, and the rest is for writing to TCP.
     */
    private static final int CLOSE_LIMIT_FACTOR = 8;

    /** Socket used for sending and receiving. */
    private final UdpEndpoint endpoint;

    /** Settings. */
    private final SessionConfig config;

    /** Timer that handles deadlines and sending for all sessions. */
    private final ScheduledThreadPoolExecutor timer;

    /** Current sessions. */
    private final SessionRegistry registry = new SessionRegistry();

    /** Registers itself with the socket and starts receiving. */
    public SessionManager(UdpEndpoint endpoint, SessionConfig config) {
        this.endpoint = endpoint;
        this.config = config;
        timer = createTimer();
        endpoint.addHandler(this);
    }

    /** Creates a timer that discards tasks scheduled after it is stopped. */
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

    /** Drops packets from unregistered peers and invalid packets. */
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

    /**
     * Waits until the connection with the peer is established. If a session with the same peer
     * exists, keeps it and throws an IOException.
     */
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

    /** Creates a session that is not established yet. */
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

    /** Returns the maximum payload size that can be sent on the route to the peer. */
    private int maxPayloadSize(InetSocketAddress peer) throws IOException {
        int mtu = Math.min(LocalRoute.to(peer).mtu(), MAX_MTU);
        return endpoint.dontFragment() ? mtu - HEADER_SIZE : SAFE_PAYLOAD_SIZE;
    }

    /**
     * Refuses new sessions and waits until the remaining data is sent. Closes the TCP connections
     * after the time limit. Does not close the socket.
     */
    @Override
    public void close() {
        registry.close();
        registry.all().forEach(this::finishAfterEof);
        registry.awaitEmpty(config.retransmitTimeout().multipliedBy(CLOSE_LIMIT_FACTOR));
        registry.all().forEach(Session::closeTcp);
        registry.awaitEmpty(config.retransmitTimeout());
        timer.shutdown();
    }

    /**
     * Finishes sending. If there is a TCP connection, waits for EOF first so that the data not yet
     * read can be sent.
     */
    private void finishAfterEof(Session session) {
        if (!session.finishUnlessAttached()) {
            timer.schedule(
                    session::finish, config.retransmitTimeout().toNanos(), TimeUnit.NANOSECONDS);
        }
    }
}
