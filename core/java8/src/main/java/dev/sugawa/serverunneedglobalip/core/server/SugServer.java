package dev.sugawa.serverunneedglobalip.core.server;

import dev.sugawa.serverunneedglobalip.core.SugException;
import dev.sugawa.serverunneedglobalip.core.config.CommonConfig;
import dev.sugawa.serverunneedglobalip.core.config.ConfigManager;
import dev.sugawa.serverunneedglobalip.core.config.ConfigProvider;
import dev.sugawa.serverunneedglobalip.core.config.ServerConfig;
import dev.sugawa.serverunneedglobalip.core.relay.PlayerAddresses;
import dev.sugawa.serverunneedglobalip.core.session.SessionConfig;
import dev.sugawa.serverunneedglobalip.core.session.SessionManager;
import dev.sugawa.serverunneedglobalip.core.signaling.ConnectionIdFilter;
import dev.sugawa.serverunneedglobalip.core.signaling.http.HttpServerSignaling;
import dev.sugawa.serverunneedglobalip.core.stun.NatChecker;
import dev.sugawa.serverunneedglobalip.core.udp.UdpEndpoint;
import java.io.Closeable;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * Exposes a Minecraft server without a global IP address. Each instance can be started only once.
 */
public final class SugServer implements Closeable {
    /**
     * Extra time to wait for the response to a connect request, added to the server's STUN timeout.
     * Kept shorter than that of the client.
     */
    private static final Duration RESPONSE_MARGIN = Duration.ofSeconds(5);

    /** Settings. */
    private final ConfigManager config;

    /** Work done only in SRV_US mode. */
    private final SrvUsMode srvUsMode;

    /** TCP port that Minecraft listens on. */
    private final int minecraftPort;

    /** Source of the current status to show in the server list. */
    private final Supplier<Optional<String>> status;

    /** Check of connection IDs. */
    private final ConnectionIdFilter connectionIds;

    /** Receives the notifications. */
    private final SugServerListener listener;

    /** Tests whether HELLO may be sent to a client address. */
    private final Predicate<InetSocketAddress> reachableClient;

    /** Actual IPs of the players. */
    private final PlayerAddresses playerAddresses = new PlayerAddresses();

    /** Resources used for the relay. */
    private final OpenResources relaying = new OpenResources();

    /**
     * Resources used to accept connect requests and refresh the server info. Closed before the
     * relay.
     */
    private final OpenResources signaling = new OpenResources();

    /** Whether {@link #start} was called. */
    private final AtomicBoolean started = new AtomicBoolean();

    /**
     * Creates a server. gameDirectory is the base of relative paths in the config, and also holds
     * the files created in SRV_US mode.
     *
     * @param status source of the JSON that Minecraft returns to a normal status ping. Called in
     *     another thread each time the server info is returned
     * @param connectionIds selects who may get answers to server info and connect requests
     */
    public SugServer(
            ConfigProvider config,
            Path gameDirectory,
            int minecraftPort,
            Supplier<Optional<String>> status,
            ConnectionIdFilter connectionIds,
            SugServerListener listener) {
        this(
                config,
                new SrvUsMode(gameDirectory, config, TunnelOpener::openSrvUs, listener),
                minecraftPort,
                status,
                connectionIds,
                listener,
                GlobalUnicast::contains);
    }

    SugServer(
            ConfigProvider config,
            SrvUsMode srvUsMode,
            int minecraftPort,
            Supplier<Optional<String>> status,
            ConnectionIdFilter connectionIds,
            SugServerListener listener,
            Predicate<InetSocketAddress> reachableClient) {
        this.config = new ConfigManager(config);
        this.srvUsMode = srvUsMode;
        this.minecraftPort = minecraftPort;
        this.status = status;
        this.connectionIds = connectionIds;
        this.listener = listener;
        this.reachableClient = reachableClient;
    }

    /**
     * Blocks until the NAT check is done and listening starts. Does not wait for the connection to
     * srv.us. Closes itself on failure, so create a new instance to retry.
     */
    public void start() throws SugException, IOException {
        if (!started.compareAndSet(false, true)) {
            throw new IllegalStateException("Already started");
        }
        try {
            open(config.common(), config.server());
        } catch (SugException | IOException | RuntimeException e) {
            close();
            throw e;
        }
    }

    /** Returns the mapping from the source that Minecraft sees to the player's actual IP. */
    public PlayerAddresses playerAddresses() {
        return playerAddresses;
    }

    /**
     * Stops accepting connect requests and refreshing the server info. Keeps the current relays.
     * Does not block. Call this when Minecraft starts shutting down.
     */
    public void stopAccepting() {
        signaling.close();
    }

    /**
     * Refuses new connections and blocks until the remaining data is sent. Call this after
     * Minecraft disconnects the players. Later calls do nothing.
     */
    @Override
    public void close() {
        stopAccepting();
        relaying.close();
    }

    /** Opens everything in the reverse order of closing. */
    private void open(CommonConfig common, ServerConfig server) throws SugException, IOException {
        UdpEndpoint endpoint = relaying.add(UdpEndpoint.open(server.sugPort()));
        SessionManager sessions = relaying.add(new SessionManager(endpoint, sessionConfig(common)));
        NatChecker nat =
                new NatChecker(endpoint, common.stun1(), common.stun2(), common.checkTimeout());
        InetSocketAddress global = nat.check();
        HttpServerSignaling http = openHttp(common, server);
        ServerAddressesFactory addresses =
                new ServerAddressesFactory(server.serverIp(), common.stun1(), minecraftPort);
        PlayerConnector connector =
                new PlayerConnector(nat, sessions, minecraftPort, playerAddresses);
        http.start(
                addresses.create(global),
                new RequestDispatcher(connector, this::notifyConnectFailed, reachableClient));
        signaling
                .add(
                        new ServerInfoRefresher(
                                server.serverinfoInterval(),
                                () -> http.publish(addresses.create(nat.check())),
                                this::notifyServerInfoFailed))
                .start();
        publish(server, http.address());
    }

    /**
     * Exposes the HTTP listener through srv.us. In HTTP mode, reports the address for the user to
     * expose.
     */
    private void publish(ServerConfig server, InetSocketAddress listening)
            throws SugException, IOException {
        switch (server.mode()) {
            case SRV_US:
                signaling.add(srvUsMode.start(server.srvUs(), listening.getPort()));
                break;
            case HTTP:
                listener.onHttpModeStarted(listening);
                break;
            default:
                throw new AssertionError(server.mode());
        }
    }

    /** Prepares the HTTP listener. */
    private HttpServerSignaling openHttp(CommonConfig common, ServerConfig server)
            throws IOException {
        Duration responseTimeout = common.checkTimeout().plus(RESPONSE_MARGIN);
        return signaling.add(
                new HttpServerSignaling(server.httpPort(), responseTimeout, status, connectionIds));
    }

    /** Extracts the session settings. */
    private static SessionConfig sessionConfig(CommonConfig common) {
        return new SessionConfig(
                common.helloTimeout(),
                common.helloCount(),
                common.retransmitTimeout(),
                common.ackDelay());
    }

    /** Reports a failure unless it is caused by stopping. */
    private void notifyServerInfoFailed(Exception cause) {
        if (!signaling.isClosed()) {
            listener.onServerInfoFailed(cause);
        }
    }

    /** Reports a failure unless it is caused by stopping. */
    private void notifyConnectFailed(InetSocketAddress client, Exception cause) {
        if (!signaling.isClosed()) {
            listener.onConnectFailed(client, cause);
        }
    }
}
