package dev.sugawa.serverunneedglobalip.core.server;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.sugawa.serverunneedglobalip.core.client.ListedServer;
import dev.sugawa.serverunneedglobalip.core.client.SugClient;
import dev.sugawa.serverunneedglobalip.core.client.TestSugClients;
import dev.sugawa.serverunneedglobalip.core.config.ConfigItem;
import dev.sugawa.serverunneedglobalip.core.signaling.GameVersion;
import dev.sugawa.serverunneedglobalip.core.signaling.ServerInfo;
import dev.sugawa.serverunneedglobalip.core.signaling.SignalingException;
import dev.sugawa.serverunneedglobalip.core.signaling.ntfy.FakeNtfy;
import dev.sugawa.serverunneedglobalip.core.stun.FakeStunServer;
import dev.sugawa.serverunneedglobalip.core.stun.StunConnectionFaildException;
import java.io.IOException;
import java.net.DatagramSocket;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;
import java.util.function.UnaryOperator;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.AutoClose;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.DisabledOnOs;
import org.junit.jupiter.api.condition.OS;

/** 偽のSTUNとNtfyで, サーバとクライアントを通して確かめる. */
class NtfyModeTest {
    private static final String ADDRESS = FakeNtfy.TOPIC + ".sug";
    private static final GameVersion VERSION = new GameVersion("26.3", 777);
    private static final byte[] MESSAGE = "Server closed".repeat(1000).getBytes();

    /** 待ち受けていないポート. */
    private static final String SILENT_STUN = "127.0.0.1:1";

    private final Set<Thread> threadsBefore = Thread.getAllStackTraces().keySet();
    private final int sugPort = unusedUdpPort();
    private volatile UnaryOperator<InetSocketAddress> translation = UnaryOperator.identity();
    private final RecordingListener listener = new RecordingListener();
    private final TestConfig config =
            new TestConfig()
                    .with(ConfigItem.TOPIC, FakeNtfy.TOPIC)
                    .with(ConfigItem.SUG_PORT, sugPort)
                    .with(ConfigItem.HELLO_TIMEOUT, "4s")
                    .with(ConfigItem.HELLO_COUNT, 40)
                    .with(ConfigItem.ACK_DELAY, "10ms");
    @AutoClose private final ServerSocket minecraft = new ServerSocket();
    @AutoClose private final FakeNtfy ntfy = new FakeNtfy();

    @AutoClose
    private final FakeStunServer stun = FakeStunServer.behind(source -> translation.apply(source));

    NtfyModeTest() throws IOException {
        minecraft.bind(new InetSocketAddress("127.0.0.1", 0));
        config.with(ConfigItem.STUN1, stun.address()).with(ConfigItem.STUN2, stun.address());
    }

    @AfterEach
    void leavesNoThreads() throws InterruptedException {
        assertThreadsEnd("sug-");
        assertThreadsEnd("HttpClient-");
    }

    @Test
    @DisabledOnOs(OS.MAC)
    void relaysThroughNatUntilServerCloses() throws Exception {
        try (FakeNat nat = new FakeNat(sugPort);
                SugServer server = server(() -> "motd");
                SugClient client = TestSugClients.create(config, ntfy.uri())) {
            translation = nat::translate;
            server.start();
            String address = listener.addresses.take();
            InetSocketAddress lan = (InetSocketAddress) minecraft.getLocalSocketAddress();
            assertEquals(
                    new ListedServer(
                            new ServerInfo(nat.serverGlobal(), lan, "motd", VERSION),
                            Optional.empty()),
                    client.list(address));

            List<Thread> notified = new ArrayList<>();
            InetSocketAddress destination =
                    client.connect(address, () -> notified.add(Thread.currentThread()));
            assertEquals(List.of(Thread.currentThread()), notified);
            try (Socket player = connect(destination)) {
                try (Socket onServer = withTimeout(minecraft.accept())) {
                    server.stopAccepting();
                    assertThreadsEnd("sug-ntfy-subscription");
                    requestFrom(1);
                    assertEquals(
                            Optional.of(nat.clientGlobal().getAddress()),
                            server.playerAddresses()
                                    .find((InetSocketAddress) onServer.getRemoteSocketAddress()));
                    player.getOutputStream().write(MESSAGE);
                    assertArrayEquals(
                            MESSAGE, onServer.getInputStream().readNBytes(MESSAGE.length));
                    onServer.getOutputStream().write(MESSAGE);
                }
                stop(server);
                assertArrayEquals(MESSAGE, player.getInputStream().readAllBytes());
            }
            assertEquals(1, ntfy.bodies("response").size());
            assertThreadsEnd("sug-");
        }
        assertEquals(List.of(), List.copyOf(listener.failedClients));
    }

    @Test
    void returnsLanAddressWhenGlobalIpMatches() throws Exception {
        config.with(ConfigItem.SERVER_IP, "192.168.1.10").with(ConfigItem.HELLO_TIMEOUT, "50ms");
        InetSocketAddress lan = new InetSocketAddress("192.168.1.10", minecraft.getLocalPort());
        try (SugServer server = server(() -> "");
                SugClient client = TestSugClients.create(config, ntfy.uri())) {
            server.start();
            Runnable failingCallback =
                    () -> {
                        throw new IllegalStateException("test");
                    };
            assertEquals(lan, client.connect(ADDRESS, failingCallback));
            assertEquals(List.of(), ntfy.bodies("request"));

            String outdated = ntfy.bodies("serverinfo").get(0).replace("127.0.0.1", "203.0.113.1");
            ntfy.add(0, "serverinfo", outdated);
            assertEquals(lan, client.connect(ADDRESS, () -> {}));
            assertEquals(1, ntfy.bodies("response").size());
            assertThreadsEnd("sug-request");
            assertEquals(List.of(), List.copyOf(listener.failedClients));
        }
    }

    @Test
    void refreshesServerInfoEvenAfterFailure() throws Exception {
        config.with(ConfigItem.SERVERINFO_INTERVAL, "20ms");
        AtomicInteger calls = new AtomicInteger();
        IllegalStateException failure = new IllegalStateException("test");
        Supplier<String> motd =
                () -> {
                    if (calls.incrementAndGet() == 2) {
                        throw failure;
                    }
                    return "motd" + calls;
                };
        try (SugServer server = server(motd)) {
            server.start();
            assertEquals(failure, listener.serverInfoFailures.take());
            while (ntfy.bodies("serverinfo").size() < 2) {
                Thread.sleep(5);
            }
            assertTrue(ntfy.bodies("serverinfo").get(1).contains("motd3"));
        }
    }

    @Test
    void limitsConcurrentRequestsIgnoringDuplicates() throws Exception {
        translation = source -> new InetSocketAddress("203.0.113.1", source.getPort());
        try (SugServer server = server(() -> "")) {
            server.start();
            requestFrom(1);
            for (int port = 1; port <= RequestDispatcher.MAX_CONCURRENT + 1; port++) {
                requestFrom(port);
            }
            assertEquals(
                    new InetSocketAddress("127.0.0.1", RequestDispatcher.MAX_CONCURRENT + 1),
                    listener.failedClients.take());
        }
        assertEquals(List.of(), List.copyOf(listener.failedClients));
    }

    @Test
    void failsToStartWithoutStunButClientStillGetsServerInfo() throws Exception {
        config.with(ConfigItem.CHECK_TIMEOUT, "50ms").with(ConfigItem.STUN2, SILENT_STUN);
        ntfy.add(
                0,
                "serverinfo",
                "{\"server\":\"203.0.113.1:1\",\"server_lan\":\"192.168.1.10:2\"}");
        try (SugServer server = server(() -> "");
                SugClient client = TestSugClients.create(config, ntfy.uri())) {
            assertThrows(StunConnectionFaildException.class, server::start);
            assertEquals(List.of(), List.copyOf(listener.addresses));
            assertThrows(
                    StunConnectionFaildException.class,
                    () -> client.connect(ADDRESS, Assertions::fail));
            ListedServer listed = client.list(ADDRESS);
            assertEquals(1, listed.info().global().getPort());
            assertInstanceOf(StunConnectionFaildException.class, listed.natFailure().get());
            assertThreadsEnd("sug-");
        }
    }

    @Test
    void savesGeneratedTopicAndReleasesEverythingWhenNtfyRejectsIt() throws Exception {
        config.with(ConfigItem.TOPIC, "");
        assertThrows(SignalingException.class, server(() -> "")::start);
        String address = listener.addresses.take();
        assertTrue(address.matches("[a-z0-9]{12}\\.sug"));
        assertEquals(address, config.saved.get(ConfigItem.TOPIC) + ".sug");
    }

    @Test
    void releasesEverythingWhenClosedBeforeOrDuringStart() throws Exception {
        SugServer closedBefore = server(() -> "");
        closedBefore.close();
        assertThrows(IOException.class, closedBefore::start);

        config.with(ConfigItem.SUG_PORT, unusedUdpPort());
        SugServer[] closedDuring = new SugServer[1];
        closedDuring[0] =
                server(() -> {
                    closedDuring[0].close();
                    return "";
                });
        assertThrows(SignalingException.class, closedDuring[0]::start);
        assertEquals(List.of(), ntfy.bodies("serverinfo"));
    }

    private SugServer server(Supplier<String> motd) {
        return new SugServer(
                config,
                minecraft.getLocalPort(),
                motd,
                VERSION,
                listener,
                ntfy.uri(),
                client -> true);
    }

    /** tryの途中で閉じる. */
    private static void stop(SugServer server) {
        server.close();
    }

    private void requestFrom(int port) {
        ntfy.add(0, "request", "127.0.0.1:" + port);
    }

    /** テストの開始後に作られたスレッドが終わるのを待つ. UDPソケットの残りも受信スレッドで分かる. */
    private void assertThreadsEnd(String prefix) throws InterruptedException {
        for (Thread thread : Thread.getAllStackTraces().keySet()) {
            if (!threadsBefore.contains(thread) && thread.getName().startsWith(prefix)) {
                assertTrue(thread.join(Duration.ofSeconds(2)), thread::getName);
            }
        }
    }

    private static int unusedUdpPort() throws IOException {
        try (DatagramSocket socket = new DatagramSocket(new InetSocketAddress("0.0.0.0", 0))) {
            return socket.getLocalPort();
        }
    }

    private static Socket connect(InetSocketAddress destination) throws IOException {
        return withTimeout(new Socket(destination.getAddress(), destination.getPort()));
    }

    /** ソケットの読み取りはinterruptできないので, 失敗したときに止まらないようにする. */
    private static Socket withTimeout(Socket socket) throws IOException {
        socket.setSoTimeout(4000);
        return socket;
    }
}
