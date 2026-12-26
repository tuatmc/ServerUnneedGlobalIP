package dev.sugawa.serverunneedglobalip.core.client;

import dev.sugawa.serverunneedglobalip.core.SugException;
import dev.sugawa.serverunneedglobalip.core.config.CommonConfig;
import dev.sugawa.serverunneedglobalip.core.relay.ClientRelay;
import dev.sugawa.serverunneedglobalip.core.session.Role;
import dev.sugawa.serverunneedglobalip.core.session.Session;
import dev.sugawa.serverunneedglobalip.core.session.SessionConfig;
import dev.sugawa.serverunneedglobalip.core.session.SessionManager;
import dev.sugawa.serverunneedglobalip.core.signaling.ServerAddresses;
import dev.sugawa.serverunneedglobalip.core.signaling.http.HttpClientSignaling;
import dev.sugawa.serverunneedglobalip.core.stun.NatChecker;
import dev.sugawa.serverunneedglobalip.core.udp.UdpEndpoint;
import java.io.Closeable;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.time.Duration;
import java.util.function.Consumer;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/** UDP port used by one connection. Keeps using the same port from STUN to the data transfer. */
final class ClientConnection implements Closeable {
    /** Logger. */
    private static final Logger LOGGER = LogManager.getLogger(ClientConnection.class);

    /**
     * Extra time to wait for the response, added to the client's own STUN timeout. The server also
     * runs a STUN check before it responds.
     */
    private static final Duration RESPONSE_MARGIN = Duration.ofSeconds(10);

    /** Shortest time to wait for the response, as the server's STUN timeout may be longer. */
    private static final Duration MIN_RESPONSE_TIMEOUT = Duration.ofSeconds(30);

    /** Socket used for sending and receiving. */
    private final UdpEndpoint endpoint = UdpEndpoint.open(0);

    /** Source of the global address. */
    private final NatChecker nat;

    /** Session with the server. */
    private final SessionManager sessions;

    /** Time to wait for the response. */
    private final Duration responseTimeout;

    /** Callback to run after closing. */
    private final Consumer<ClientConnection> onClosed;

    ClientConnection(CommonConfig config, Consumer<ClientConnection> onClosed) throws IOException {
        nat = new NatChecker(endpoint, config.stun1(), config.stun2(), config.checkTimeout());
        sessions = new SessionManager(endpoint, sessionConfig(config));
        responseTimeout = responseTimeout(config.checkTimeout());
        this.onClosed = onClosed;
    }

    /** Returns the time to wait for the response. */
    static Duration responseTimeout(Duration checkTimeout) {
        Duration timeout = checkTimeout.plus(RESPONSE_MARGIN);
        return timeout.compareTo(MIN_RESPONSE_TIMEOUT) > 0 ? timeout : MIN_RESPONSE_TIMEOUT;
    }

    /** Extracts the session settings. */
    private static SessionConfig sessionConfig(CommonConfig config) {
        return new SessionConfig(
                config.helloTimeout(),
                config.helloCount(),
                config.retransmitTimeout(),
                config.ackDelay());
    }

    /** Finds the global address. */
    InetSocketAddress checkNat() throws SugException {
        return nat.check();
    }

    /**
     * Returns the address for Minecraft to connect to. Closes itself on disconnection if the relay
     * started, or immediately if it did not.
     */
    InetSocketAddress connect(HttpClientSignaling signaling, Runnable onNatChecked)
            throws SugException, IOException {
        boolean relaying = false;
        try {
            InetSocketAddress self = checkNat();
            notifySafely(onNatChecked);
            ServerAddresses addresses = signaling.fetchServerInfo().addresses();
            if (isSameNetwork(self, addresses.global())) {
                return addresses.lan();
            }
            InetSocketAddress server = signaling.request(self, responseTimeout);
            if (isSameNetwork(self, server)) {
                return addresses.lan();
            }
            InetSocketAddress destination = startRelay(server);
            relaying = true;
            return destination;
        } finally {
            if (!relaying) {
                close();
            }
        }
    }

    /** Runs the callback without letting its failure stop the connection. */
    private static void notifySafely(Runnable onNatChecked) {
        try {
            onNatChecked.run();
        } catch (RuntimeException e) {
            LOGGER.warn("Failed to notify the completion of the NAT check", e);
        }
    }

    /** Returns whether the global IPs match, which is taken to mean the same LAN. */
    private static boolean isSameNetwork(InetSocketAddress self, InetSocketAddress server) {
        return self.getAddress().equals(server.getAddress());
    }

    /** Connects by hole punching and starts the relay. */
    private InetSocketAddress startRelay(InetSocketAddress server)
            throws SugException, IOException {
        Session session = sessions.connect(server, Role.CLIENT);
        session.onClose(this::close);
        return ClientRelay.start(session);
    }

    /** Closes after sending the remaining data. Can be called any number of times. */
    @Override
    public void close() {
        sessions.close();
        try {
            endpoint.close();
        } catch (IOException e) {
            LOGGER.warn("Failed to close the UDP socket", e);
        }
        onClosed.accept(this);
    }
}
