package dev.sugawa.serverunneedglobalip.core.signaling.http;

import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;
import dev.sugawa.serverunneedglobalip.core.signaling.ConnectionIdFilter;
import dev.sugawa.serverunneedglobalip.core.signaling.ServerAddresses;
import dev.sugawa.serverunneedglobalip.core.signaling.SignalingException;
import java.io.Closeable;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.time.Duration;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Supplier;

/** Server side of the HTTP signaling. Listens only on 127.0.0.1. */
public final class HttpServerSignaling implements Closeable {
    /** Number of threads used for responses. */
    private static final int HANDLER_THREADS = 32;

    /**
     * Maximum number of requests waiting for a thread. Connections over the limit are closed
     * immediately.
     */
    private static final int QUEUED_REQUESTS = 32;

    /**
     * Time a request may use a thread until it has been read completely. Keeps slow requests from
     * occupying threads.
     */
    static final Duration READ_LIMIT = Duration.ofSeconds(5);

    /** Address to listen on. */
    private final InetSocketAddress address;

    /** Time to wait for the response to a connect request. */
    private final Duration responseTimeout;

    /** Limit on the number of connect requests. */
    private final RequestRateLimit rateLimit;

    /** Handler for serverinfo. */
    private final ServerInfoHandler serverInfo;

    /** Check of the connection ID. */
    private final ConnectionIdGate gate;

    /** Listener. Null before starting and after closing. */
    private HttpServer server;

    /** Handler for connect requests. Null before starting. */
    private ConnectHandler connect;

    /** Handler threads. */
    private final HandlerThreads handlers;

    /** Whether this is closed. */
    private boolean closed;

    /**
     * {@code responseTimeout} must be longer than the STUN time limit of the server. {@code status}
     * is called on a handler thread each time serverinfo is returned.
     */
    public HttpServerSignaling(
            int port,
            Duration responseTimeout,
            Supplier<Optional<String>> status,
            ConnectionIdFilter connectionIds) {
        this(
                port,
                responseTimeout,
                status,
                connectionIds,
                RequestRateLimit.standard(),
                new HandlerThreads(HANDLER_THREADS, QUEUED_REQUESTS, READ_LIMIT));
    }

    HttpServerSignaling(
            int port,
            Duration responseTimeout,
            Supplier<Optional<String>> status,
            ConnectionIdFilter connectionIds,
            RequestRateLimit rateLimit,
            HandlerThreads handlers) {
        this.address = new InetSocketAddress("127.0.0.1", port);
        this.responseTimeout = responseTimeout;
        this.serverInfo = new ServerInfoHandler(status);
        this.gate = new ConnectionIdGate(connectionIds);
        this.rateLimit = rateLimit;
        this.handlers = handlers;
    }

    /** Starts listening. {@code onRequest} is called on a handler thread, so it must not block. */
    public synchronized void start(
            ServerAddresses addresses, Consumer<HttpConnectRequest> onRequest)
            throws SignalingException {
        if (closed || server != null) {
            throw new SignalingException("The HTTP listener is already closed or started");
        }
        serverInfo.update(addresses);
        connect = new ConnectHandler(onRequest, rateLimit, responseTimeout);
        server = bind();
        handle(ServerInfoHandler.PATH, serverInfo);
        handle(ConnectHandler.PATH, connect);
        server.setExecutor(handlers);
        server.start();
    }

    /** Changes the addresses returned by serverinfo. */
    public void publish(ServerAddresses addresses) {
        serverInfo.update(addresses);
    }

    /** Returns the address actually listened on. Before starting, returns the configured value. */
    public synchronized InetSocketAddress address() {
        return server == null ? address : server.getAddress();
    }

    /**
     * Fails the waiting connect requests and stops listening. Does not wait for the handler threads
     * to end.
     */
    @Override
    public synchronized void close() {
        closed = true;
        handlers.close();
        if (server == null) {
            return;
        }
        connect.failAll();
        server.stop(0);
        server = null;
    }

    /** Registers the handler to run after the connection ID check. */
    private void handle(String path, HttpHandler handler) {
        server.createContext(path, handler).getFilters().add(gate);
    }

    /** Prepares the listener. On failure, also stops the handler threads. */
    private HttpServer bind() throws HttpPortUnavailableException {
        try {
            return HttpServer.create(address, 0);
        } catch (IOException e) {
            handlers.close();
            throw new HttpPortUnavailableException(
                    "Could not listen on HTTP_PORT (" + address.getPort() + "): " + e.getMessage(),
                    e);
        }
    }
}
