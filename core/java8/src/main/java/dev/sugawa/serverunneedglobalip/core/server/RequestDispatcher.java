package dev.sugawa.serverunneedglobalip.core.server;

import dev.sugawa.serverunneedglobalip.core.DaemonThreads;
import dev.sugawa.serverunneedglobalip.core.SugException;
import dev.sugawa.serverunneedglobalip.core.session.Session;
import dev.sugawa.serverunneedglobalip.core.signaling.http.HttpConnectRequest;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Semaphore;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Predicate;

/** Handles each connect request in a separate thread. */
final class RequestDispatcher implements Consumer<HttpConnectRequest> {
    /**
     * Maximum number of requests handled at the same time. Even if a third party who knows the host
     * name keeps sending requests, threads and STUN queries do not increase beyond this.
     */
    static final int MAX_CONCURRENT = 16;

    /** Remaining number of requests that can be handled. */
    private final Semaphore permits = new Semaphore(MAX_CONCURRENT);

    /** Clients that are being handled or are connected. */
    private final Set<InetSocketAddress> clients = ConcurrentHashMap.newKeySet();

    /** Procedure to connect a player. */
    private final PlayerConnector connector;

    /** Receives the failures. */
    private final BiConsumer<InetSocketAddress, Exception> onFailure;

    /** Tests whether HELLO may be sent to a client address. */
    private final Predicate<InetSocketAddress> reachableClient;

    RequestDispatcher(
            PlayerConnector connector,
            BiConsumer<InetSocketAddress, Exception> onFailure,
            Predicate<InetSocketAddress> reachableClient) {
        this.connector = connector;
        this.onFailure = onFailure;
        this.reachableClient = reachableClient;
    }

    /**
     * Starts handling a request. Refuses requests from unreachable addresses and from clients that
     * are being handled or are connected.
     */
    @Override
    public void accept(HttpConnectRequest request) {
        InetSocketAddress client = request.client();
        if (!reachableClient.test(client)) {
            request.refuse();
            onFailure.accept(
                    client,
                    new IOException(
                            "Ignored the request because the reported address is not a global"
                                    + " IPv4 address"));
            return;
        }
        if (!clients.add(client)) {
            request.refuse();
            return;
        }
        if (!permits.tryAcquire()) {
            clients.remove(client);
            request.refuse();
            onFailure.accept(
                    client,
                    new IOException(
                            "Ignored the request because there are too many connection requests"));
            return;
        }
        DaemonThreads.start("sug-request", () -> process(request));
    }

    /**
     * Handles a request until the relay starts, the relay turns out to be unnecessary, or an error
     * occurs.
     */
    private void process(HttpConnectRequest request) {
        try {
            Optional<Session> session = connect(request);
            if (session.isPresent()) {
                connector.relay(session.get());
            }
        } catch (SugException | IOException | RuntimeException e) {
            request.fail();
            onFailure.accept(request.client(), e);
        } finally {
            permits.release();
        }
    }

    /**
     * Connects to the client. Accepts the same client again if there is no session or once the
     * session is discarded.
     */
    private Optional<Session> connect(HttpConnectRequest request) throws SugException, IOException {
        InetSocketAddress client = request.client();
        try {
            Optional<Session> session = connector.connect(request);
            if (session.isPresent()) {
                session.get().onClose(() -> clients.remove(client));
            } else {
                clients.remove(client);
            }
            return session;
        } catch (SugException | IOException | RuntimeException e) {
            clients.remove(client);
            throw e;
        }
    }
}
