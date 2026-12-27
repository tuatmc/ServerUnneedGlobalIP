package dev.sugawa.serverunneedglobalip.core.relay;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

import dev.sugawa.serverunneedglobalip.core.TestData;
import dev.sugawa.serverunneedglobalip.core.session.HelloTimeoutException;
import dev.sugawa.serverunneedglobalip.core.session.Role;
import dev.sugawa.serverunneedglobalip.core.session.Session;
import dev.sugawa.serverunneedglobalip.core.session.SessionConfig;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.time.Duration;
import java.util.Optional;
import java.util.Random;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AutoClose;
import org.junit.jupiter.api.Test;

/** Tests the relays of both ends, connected over real UDP and TCP on the loopback address. */
class RelayTest {
    private static final SessionConfig CONFIG = config(Duration.ofSeconds(2));

    /** Large enough to be split into several DATA packets. */
    private static final byte[] MESSAGE = randomBytes(50_000);

    /**
     * Large enough to block TCP writes to a peer that does not read. Sent in parts so that the UDP
     * receive buffer does not overflow.
     */
    private static final int MORE_THAN_TCP_BUFFERS = 4_000_000;

    /** Port that the OS does not assign to other tests. */
    private static final int UNUSED_PORT = 1;

    @AutoClose private final ServerSocket minecraft = new ServerSocket();
    private final PlayerAddresses addresses = new PlayerAddresses();

    RelayTest() throws IOException {
        minecraft.setReceiveBufferSize(4096);
        minecraft.bind(Loopback.port(0));
    }

    @Test
    void relaysBothWaysUntilPlayerDisconnects() throws Exception {
        try (SugPeer server = new SugPeer(CONFIG);
                SugPeer client = new SugPeer(CONFIG);
                Relayed relayed = relay(server, client)) {
            InetSocketAddress tcpRemote =
                    (InetSocketAddress) relayed.onServer.getRemoteSocketAddress();
            assertEquals(Optional.of(client.address.getAddress()), addresses.find(tcpRemote));
            assertThrows(
                    IOException.class, () -> server.manager.connect(client.address, Role.SERVER));

            assertDelivers(relayed.player, relayed.onServer);
            assertDelivers(relayed.onServer, relayed.player);

            CountDownLatch closed = closedLatch(relayed.link.server, relayed.link.client);
            relayed.player.close();
            assertEquals(-1, relayed.onServer.getInputStream().read());
            relayed.onServer.close();
            closed.await();
            assertEquals(Optional.empty(), addresses.find(tcpRemote));
        }
    }

    @Test
    void closeDeliversLastDataEvenToPlayerConnectingAfterwards() throws Exception {
        try (SugPeer server = new SugPeer(CONFIG);
                SugPeer client = new SugPeer(CONFIG)) {
            SugPeer.Link link = SugPeer.link(server, client);
            ServerRelay.start(link.server, minecraft.getLocalPort(), addresses);
            InetSocketAddress destination = ClientRelay.start(link.client);
            try (Socket onServer = minecraft.accept()) {
                onServer.getOutputStream().write(MESSAGE);
            }
            server.manager.close();

            try (Socket player = connect(destination)) {
                assertArrayEquals(MESSAGE, TestData.readAll(player.getInputStream()));
            }
        }
    }

    @Test
    void addressIsKeptUntilSlowMinecraftHandlesPlayerWhoLeft() throws Exception {
        try (SugPeer server = new SugPeer(CONFIG);
                SugPeer client = new SugPeer(CONFIG)) {
            SugPeer.Link link = SugPeer.link(server, client);
            CountDownLatch forgotten = closedLatch(link.server);
            ServerRelay.start(link.server, minecraft.getLocalPort(), addresses);
            try (Socket player = connect(ClientRelay.start(link.client))) {
                player.getOutputStream().write(1);
            }
            assertFalse(forgotten.await(1500, TimeUnit.MILLISECONDS));

            try (Socket onServer = withTimeout(minecraft.accept())) {
                assertEquals(
                        Optional.of(client.address.getAddress()),
                        addresses.find((InetSocketAddress) onServer.getRemoteSocketAddress()));
                assertEquals(1, onServer.getInputStream().read());
                assertEquals(-1, onServer.getInputStream().read());
            }
            forgotten.await();
        }
    }

    @Test
    void minecraftThatStopsReadingDoesNotBlockOthers() throws Exception {
        SessionConfig config = config(Duration.ofMillis(100));
        try (SugPeer server = new SugPeer(config);
                SugPeer stuckClient = new SugPeer(config);
                SugPeer client = new SugPeer(config);
                Relayed stuck = relay(server, stuckClient);
                Relayed other = relay(server, client)) {
            for (int sent = 0; sent < MORE_THAN_TCP_BUFFERS; sent += MESSAGE.length) {
                stuck.player.getOutputStream().write(MESSAGE);
                other.player.getOutputStream().write(1);
                assertEquals(1, other.onServer.getInputStream().read());
                other.onServer.getOutputStream().write(2);
                assertEquals(2, other.player.getInputStream().read());
            }
        }
    }

    @Test
    void closeForciblyClosesTcpThatNeverEnds() throws Exception {
        SessionConfig config = config(Duration.ofMillis(20));
        try (SugPeer server = new SugPeer(config);
                SugPeer client = new SugPeer(config)) {
            CountDownLatch tcpClosed = new CountDownLatch(1);
            SugPeer.link(server, client).server.attach(tcpClosed::countDown);
            server.manager.close();
            assertEquals(0, tcpClosed.getCount());
        }
    }

    @Test
    void sessionsWithoutTcpEndOnStartFailureAndOnCloseFromListener() throws Exception {
        try (SugPeer server = new SugPeer(CONFIG);
                SugPeer failingClient = new SugPeer(CONFIG);
                SugPeer waitingClient = new SugPeer(CONFIG)) {
            SugPeer.Link failing = SugPeer.link(server, failingClient);
            SugPeer.Link waiting = SugPeer.link(server, waitingClient);
            failing.server.onClose(server.manager::close);
            CountDownLatch closed = closedLatch(failing.server, failing.client, waiting.server);

            assertThrows(
                    IOException.class,
                    () -> ServerRelay.start(failing.server, UNUSED_PORT, addresses));
            try (Socket player = connect(ClientRelay.start(failing.client))) {
                assertEquals(-1, player.getInputStream().read());
            }
            closed.await();
        }
    }

    @Test
    void silentPeerTimesOutWithoutLeavingRegistration() throws Exception {
        SessionConfig config =
                new SessionConfig(
                        Duration.ofMillis(50), 3, Duration.ofSeconds(1), Duration.ofMillis(10));
        try (SugPeer client = new SugPeer(config);
                SugPeer silent = new SugPeer(config)) {
            for (int i = 0; i < 2; i++) {
                assertThrows(
                        HelloTimeoutException.class,
                        () -> client.manager.connect(silent.address, Role.CLIENT));
            }
        }
    }

    private static SessionConfig config(Duration retransmitTimeout) {
        return new SessionConfig(
                Duration.ofSeconds(4), 40, retransmitTimeout, Duration.ofMillis(10));
    }

    private static byte[] randomBytes(int size) {
        byte[] bytes = new byte[size];
        new Random(1).nextBytes(bytes);
        return bytes;
    }

    /** Connects both sides and links the player to Minecraft. */
    private Relayed relay(SugPeer server, SugPeer client) throws Exception {
        SugPeer.Link link = SugPeer.link(server, client);
        ServerRelay.start(link.server, minecraft.getLocalPort(), addresses);
        Socket onServer = withTimeout(minecraft.accept());
        return new Relayed(link, connect(ClientRelay.start(link.client)), onServer);
    }

    private static Socket connect(InetSocketAddress destination) throws IOException {
        return withTimeout(new Socket(destination.getAddress(), destination.getPort()));
    }

    /** Keeps a failed test from hanging, because socket reads cannot be interrupted. */
    private static Socket withTimeout(Socket socket) throws IOException {
        socket.setSoTimeout(4000);
        return socket;
    }

    private static void assertDelivers(Socket from, Socket to) throws IOException {
        from.getOutputStream().write(MESSAGE);
        assertArrayEquals(MESSAGE, TestData.read(to.getInputStream(), MESSAGE.length));
    }

    /** Reaches zero when all sessions are discarded. */
    private static CountDownLatch closedLatch(Session... sessions) {
        CountDownLatch latch = new CountDownLatch(sessions.length);
        for (Session session : sessions) {
            session.onClose(latch::countDown);
        }
        return latch;
    }

    /** State connected from the player to the Minecraft server. */
    private static final class Relayed implements AutoCloseable {
        private final SugPeer.Link link;
        private final Socket player;
        private final Socket onServer;

        Relayed(SugPeer.Link link, Socket player, Socket onServer) {
            this.link = link;
            this.player = player;
            this.onServer = onServer;
        }

        @Override
        public void close() throws IOException {
            player.close();
            onServer.close();
        }
    }
}
