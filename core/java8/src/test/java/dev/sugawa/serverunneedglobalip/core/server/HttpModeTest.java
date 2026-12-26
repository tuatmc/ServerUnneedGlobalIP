package dev.sugawa.serverunneedglobalip.core.server;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;

import dev.sugawa.serverunneedglobalip.core.TestData;
import dev.sugawa.serverunneedglobalip.core.client.ListedServer;
import dev.sugawa.serverunneedglobalip.core.client.SugClient;
import dev.sugawa.serverunneedglobalip.core.client.TargetServer;
import dev.sugawa.serverunneedglobalip.core.client.TestSugClients;
import dev.sugawa.serverunneedglobalip.core.config.ConfigItem;
import dev.sugawa.serverunneedglobalip.core.signaling.ServerAddresses;
import dev.sugawa.serverunneedglobalip.core.signaling.ServerInfo;
import dev.sugawa.serverunneedglobalip.core.signaling.ServerInfoJson;
import dev.sugawa.serverunneedglobalip.core.signaling.http.HttpClientSignaling;
import dev.sugawa.serverunneedglobalip.core.signaling.http.HttpTransport;
import dev.sugawa.serverunneedglobalip.core.stun.FakeStunServer;
import dev.sugawa.serverunneedglobalip.core.stun.StunConnectionFaildException;
import dev.sugawa.serverunneedglobalip.core.stun.UnSupportedNATException;
import java.io.IOException;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.URI;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.UnaryOperator;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.AutoClose;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.DisabledOnOs;
import org.junit.jupiter.api.condition.OS;

/** Tests the server and the client together with fake STUN servers. */
class HttpModeTest {
    private static final TargetServer TARGET =
            new TargetServer("example.trycloudflare.com", Optional.empty());
    private static final byte[] MESSAGE = TestData.repeat("Server closed", 1000).getBytes();

    /** Port that nothing listens on. */
    private static final String SILENT_STUN = "127.0.0.1:1";

    private final Set<Thread> threadsBefore = Thread.getAllStackTraces().keySet();
    private volatile int sugPort;
    private volatile UnaryOperator<InetSocketAddress> translation = UnaryOperator.identity();
    private final AtomicInteger statusReads = new AtomicInteger();
    private final RecordingListener listener = new RecordingListener();
    private final TestConfig config =
            new TestConfig()
                    .with(ConfigItem.MODE, "HTTP")
                    .with(ConfigItem.HELLO_TIMEOUT, "4s")
                    .with(ConfigItem.HELLO_COUNT, 40)
                    .with(ConfigItem.ACK_DELAY, "10ms");
    @AutoClose private final ServerSocket minecraft = new ServerSocket();

    @AutoClose
    private final FakeStunServer stun = FakeStunServer.behind(source -> translation.apply(source));

    HttpModeTest() throws IOException {
        minecraft.bind(new InetSocketAddress("127.0.0.1", 0));
        config.with(ConfigItem.STUN1, stun.address()).with(ConfigItem.STUN2, stun.address());
    }

    @AfterEach
    void leavesNoThreads() throws InterruptedException {
        assertThreadsEnd("sug-");
    }

    @Test
    @DisabledOnOs(OS.MAC)
    void relaysThroughNatUntilServerCloses() throws Exception {
        try (FakeNat nat = new FakeNat(() -> sugPort);
                SugServer server = server()) {
            translation = nat::translate;
            server.start();
            try (SugClient client = client()) {
                InetSocketAddress lan = (InetSocketAddress) minecraft.getLocalSocketAddress();
                ServerInfo expected =
                        new ServerInfo(new ServerAddresses(nat.serverGlobal(), lan), status(1));
                ListedServer listed = client.list(TARGET);
                assertEquals(ServerInfoJson.encode(expected), ServerInfoJson.encode(listed.info()));
                assertEquals(Optional.empty(), listed.natFailure());
                List<Thread> notified = new ArrayList<>();
                InetSocketAddress destination =
                        client.connect(TARGET, () -> notified.add(Thread.currentThread()));
                assertEquals(Arrays.asList(Thread.currentThread()), notified);
                relayUntilClosed(server, destination, nat.clientGlobal().getAddress());
            }
            assertThreadsEnd("sug-");
        }
        assertEquals(Arrays.asList(), new ArrayList<>(listener.failedClients));
    }

    @Test
    void returnsLanAddressWhenServerInfoHasSameGlobalIp() throws Exception {
        config.with(ConfigItem.SERVER_IP, "192.168.1.10").with(ConfigItem.HELLO_TIMEOUT, "50ms");
        try (SugServer server = server()) {
            server.start();
            translation = this::withOtherServerIp;
            try (SugClient client = client()) {
                Runnable failingCallback =
                        () -> {
                            throw new IllegalStateException("test");
                        };
                assertEquals(
                        new InetSocketAddress("192.168.1.10", minecraft.getLocalPort()),
                        client.connect(TARGET, failingCallback));
            }
        }
    }

    @Test
    void returnsLanAddressWhenOnlyResponseHasSameGlobalIp() throws Exception {
        config.with(ConfigItem.SERVER_IP, "192.168.1.10").with(ConfigItem.HELLO_TIMEOUT, "50ms");
        translation = this::withOtherServerIp;
        try (SugServer server = server()) {
            server.start();
            translation = UnaryOperator.identity();
            try (SugClient client = client()) {
                assertEquals(
                        new InetSocketAddress("192.168.1.10", minecraft.getLocalPort()),
                        client.connect(TARGET, () -> {}));
            }
            assertThreadsEnd("sug-request");
            assertEquals(Arrays.asList(), new ArrayList<>(listener.failedClients));
        }
    }

    @Test
    void refreshesAddressesEvenAfterFailureAndStatusOnEveryRequest() throws Exception {
        config.with(ConfigItem.SERVERINFO_INTERVAL, "20ms");
        AtomicInteger port = new AtomicInteger(1);
        try (SugServer server = server();
                HttpTransport transport = new HttpTransport()) {
            server.start();
            HttpClientSignaling signaling =
                    new HttpClientSignaling(transport, tunnel(), Optional.empty());
            assertEquals(status(1), signaling.fetchServerInfo().status());
            assertEquals(status(2), signaling.fetchServerInfo().status());

            translation = source -> new InetSocketAddress("203.0.113.1", port.getAndIncrement());
            assertInstanceOf(UnSupportedNATException.class, listener.serverInfoFailures.take());
            translation = this::withOtherServerIp;
            InetSocketAddress refreshed = new InetSocketAddress("203.0.113.1", sugPort);
            while (!signaling.fetchServerInfo().addresses().global().equals(refreshed)) {
                Thread.sleep(5);
            }
        }
    }

    @Test
    void reportsStunFailureOnEitherSide() throws Exception {
        config.with(ConfigItem.CHECK_TIMEOUT, "50ms").with(ConfigItem.STUN2, SILENT_STUN);
        assertThrows(StunConnectionFaildException.class, server()::start);
        assertEquals(Arrays.asList(), new ArrayList<>(listener.httpListening));
        assertThreadsEnd("sug-");

        config.with(ConfigItem.STUN2, stun.address());
        try (SugServer server = server()) {
            server.start();
            config.with(ConfigItem.STUN2, SILENT_STUN);
            try (SugClient client = client()) {
                assertThrows(
                        StunConnectionFaildException.class,
                        () -> client.connect(TARGET, Assertions::fail));
                ListedServer listed = client.list(TARGET);
                assertEquals(status(1), listed.info().status());
                assertInstanceOf(StunConnectionFaildException.class, listed.natFailure().get());
            }
        }
    }

    @Test
    void releasesEverythingWhenClosedBeforeOrDuringStart() throws Exception {
        config.with(ConfigItem.CHECK_TIMEOUT, "50ms");
        SugServer closedBefore = server();
        closedBefore.close();
        assertThrows(IOException.class, closedBefore::start);
        assertThreadsEnd("sug-");

        SugServer[] closedDuring = new SugServer[1];
        translation =
                source -> {
                    closedDuring[0].close();
                    return source;
                };
        closedDuring[0] = server();
        assertThrows(StunConnectionFaildException.class, closedDuring[0]::start);
        assertEquals(Arrays.asList(), new ArrayList<>(listener.httpListening));
    }

    /**
     * The relay continues after the server stops accepting, and the remaining data arrives when the
     * server is closed.
     */
    private void relayUntilClosed(
            SugServer server, InetSocketAddress destination, InetAddress actualClient)
            throws Exception {
        try (Socket player =
                withTimeout(new Socket(destination.getAddress(), destination.getPort()))) {
            try (Socket onServer = withTimeout(minecraft.accept())) {
                server.stopAccepting();
                assertThreadsEnd("sug-http-");
                assertEquals(
                        Optional.of(actualClient),
                        server.playerAddresses()
                                .find((InetSocketAddress) onServer.getRemoteSocketAddress()));
                player.getOutputStream().write(MESSAGE);
                assertArrayEquals(
                        MESSAGE, TestData.read(onServer.getInputStream(), MESSAGE.length));
                onServer.getOutputStream().write(MESSAGE);
            }
            server.close();
            assertArrayEquals(MESSAGE, TestData.readAll(player.getInputStream()));
        }
    }

    /** Server that fails if the code for SRV_US mode is called. */
    private SugServer server() throws IOException {
        useUnusedPorts();
        return new SugServer(
                config,
                null,
                minecraft.getLocalPort(),
                () -> status(statusReads.incrementAndGet()),
                connectionId -> true,
                listener,
                client -> true);
    }

    /**
     * Chooses the ports after the other sockets of the test are open, because those could take
     * them.
     */
    private void useUnusedPorts() throws IOException {
        sugPort = unusedUdpPort();
        config.with(ConfigItem.HTTP_PORT, unusedTcpPort()).with(ConfigItem.SUG_PORT, sugPort);
    }

    /** Status returned by the given read, counted from 1. */
    private static Optional<String> status(int count) {
        return Optional.of("{\"count\":" + count + "}");
    }

    private SugClient client() throws InterruptedException {
        return TestSugClients.create(config, tunnel());
    }

    /** Uses the listening address directly instead of a tunnel. */
    private URI tunnel() throws InterruptedException {
        InetSocketAddress listening = listener.httpListening.take();
        assertEquals("127.0.0.1", listening.getAddress().getHostAddress());
        return URI.create("http://127.0.0.1:" + listening.getPort() + "/");
    }

    /** Makes only the server appear with a global IP that differs from the client. */
    private InetSocketAddress withOtherServerIp(InetSocketAddress source) {
        return source.getPort() == sugPort ? new InetSocketAddress("203.0.113.1", sugPort) : source;
    }

    /**
     * Waits for the threads created after the start of the test to end. The receive thread also
     * reveals a UDP socket that is still open.
     */
    private void assertThreadsEnd(String prefix) throws InterruptedException {
        for (Thread thread : Thread.getAllStackTraces().keySet()) {
            if (!threadsBefore.contains(thread) && thread.getName().startsWith(prefix)) {
                thread.join(2000);
                assertFalse(thread.isAlive(), thread::getName);
            }
        }
    }

    private static int unusedUdpPort() throws IOException {
        try (DatagramSocket socket = new DatagramSocket(new InetSocketAddress("0.0.0.0", 0))) {
            return socket.getLocalPort();
        }
    }

    private static int unusedTcpPort() throws IOException {
        try (ServerSocket socket = new ServerSocket(0, 0, InetAddress.getByName("127.0.0.1"))) {
            return socket.getLocalPort();
        }
    }

    /** Keeps a failed test from hanging, because socket reads cannot be interrupted. */
    private static Socket withTimeout(Socket socket) throws IOException {
        socket.setSoTimeout(4000);
        return socket;
    }
}
