package dev.sugawa.serverunneedglobalip.core.client;

import dev.sugawa.serverunneedglobalip.core.SugException;
import dev.sugawa.serverunneedglobalip.core.config.ConfigManager;
import dev.sugawa.serverunneedglobalip.core.config.ConfigProvider;
import dev.sugawa.serverunneedglobalip.core.signaling.ServerInfo;
import dev.sugawa.serverunneedglobalip.core.signaling.http.HttpClientSignaling;
import java.io.Closeable;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Function;

/**
 * Fetches the info of servers exposed over https and connects to them. All methods can be called
 * from several threads at the same time.
 */
public final class SugClient implements Closeable {
    /** Settings. */
    private final ConfigManager config;

    /** Creates the URL to send requests to from the host name of a server exposed over https. */
    private final Function<String, URI> httpBaseUri;

    /** Communication with the servers. */
    private final HttpClient http = HttpClient.newHttpClient();

    /** Queries for the server list. */
    private final ServerListing listing = new ServerListing(System::nanoTime);

    /** Open connections. */
    private final Set<ClientConnection> connections = new HashSet<>();

    /** Whether closing has started. */
    private boolean closed;

    /** Creates a client. The settings are read each time they are used. */
    public SugClient(ConfigProvider config) {
        this(config, SugClient::httpsBaseUri);
    }

    SugClient(ConfigProvider config, Function<String, URI> httpBaseUri) {
        this.config = new ConfigManager(config);
        this.httpBaseUri = httpBaseUri;
    }

    /**
     * Returns whether the address may be a server exposed over https. Narrows down what to try, so
     * that requests are not sent to normal servers.
     *
     * @param address host name and port of the address that the player entered. The result is false
     *     if it has a port
     */
    public static boolean mayBeHttpServer(String address) {
        return HttpServerAddress.isCandidate(address);
    }

    /**
     * Returns what the server list shows. Blocks until both the server info fetch and the NAT check
     * end.
     *
     * <p>Results, including failures, are reused for 10 seconds after they end. The NAT check
     * starts after the server info is fetched. If it cannot be fetched, an exception is thrown.
     *
     * <p>Interrupting the calling thread stops the wait. Queries that have started continue until
     * their own time limits, for other callers that wait for the same result.
     */
    public ListedServer list(TargetServer server) throws SugException, IOException {
        return listing.list(server, () -> fetchServerInfo(server), this::checkNat);
    }

    /**
     * Blocks until connected and returns the address for Minecraft to connect to. This is the
     * server's LAN address on the same LAN, and localhost otherwise.
     *
     * <p>Interrupting the calling thread cancels the call. During hole punching, the call waits
     * until it succeeds or fails.
     *
     * @param onNatChecked called once on the calling thread right after the NAT check succeeds. Not
     *     called if it fails. The connection continues even if this throws an unchecked exception
     */
    public InetSocketAddress connect(TargetServer server, Runnable onNatChecked)
            throws SugException, IOException {
        try (HttpClientSignaling signaling = openSignaling(server)) {
            return openConnection().connect(signaling, onNatChecked);
        }
    }

    /** Aborts running operations and blocks until the remaining data of the connections is sent. */
    @Override
    public void close() {
        List<ClientConnection> remaining;
        synchronized (this) {
            closed = true;
            remaining = List.copyOf(connections);
        }
        http.shutdownNow();
        remaining.forEach(ClientConnection::close);
    }

    /** Fetches the latest server info. */
    private ServerInfo fetchServerInfo(TargetServer server) throws SugException {
        try (HttpClientSignaling signaling = openSignaling(server)) {
            return signaling.fetchServerInfo();
        }
    }

    /** Checks whether the NAT supports hole punching. Throws an exception if it does not. */
    private InetSocketAddress checkNat() throws SugException, IOException {
        try (ClientConnection connection = openConnection()) {
            return connection.checkNat();
        }
    }

    /** Prepares the communication with the server. */
    private HttpClientSignaling openSignaling(TargetServer server) {
        URI baseUri = httpBaseUri.apply(HttpServerAddress.host(server.host()));
        return new HttpClientSignaling(http, baseUri, server.connectionId());
    }

    /** Returns the URL for requests to the real tunnel. */
    private static URI httpsBaseUri(String host) {
        return URI.create("https://" + host + "/");
    }

    /** Opens a connection and remembers it until it closes. */
    private ClientConnection openConnection() throws SugException, IOException {
        ClientConnection connection = new ClientConnection(config.common(), this::forget);
        synchronized (this) {
            if (!closed) {
                connections.add(connection);
                return connection;
            }
        }
        connection.close();
        throw new IOException("Already closed");
    }

    /** Forgets a closed connection. */
    private synchronized void forget(ClientConnection connection) {
        connections.remove(connection);
    }
}
