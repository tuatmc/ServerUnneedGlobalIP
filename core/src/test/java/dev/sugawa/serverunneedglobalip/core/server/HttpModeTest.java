package dev.sugawa.serverunneedglobalip.core.server;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.sugawa.serverunneedglobalip.core.client.ListedServer;
import dev.sugawa.serverunneedglobalip.core.client.SugClient;
import dev.sugawa.serverunneedglobalip.core.client.TargetServer;
import dev.sugawa.serverunneedglobalip.core.client.TestSugClients;
import dev.sugawa.serverunneedglobalip.core.config.ConfigItem;
import dev.sugawa.serverunneedglobalip.core.signaling.ServerAddresses;
import dev.sugawa.serverunneedglobalip.core.signaling.ServerInfo;
import dev.sugawa.serverunneedglobalip.core.signaling.http.HttpClientSignaling;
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
import java.net.http.HttpClient;
import java.time.Duration;
import java.util.ArrayList;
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

/** 偽のSTUNで, サーバとクライアントを通して確かめる. */
class HttpModeTest {
    private static final TargetServer TARGET =
            new TargetServer("example.trycloudflare.com", Optional.empty());
    private static final byte[] MESSAGE = "Server closed".repeat(1000).getBytes();

    /** 待ち受けていないポート. */
    private static final String SILENT_STUN = "127.0.0.1:1";

    private final Set<Thread> threadsBefore = Thread.getAllStackTraces().keySet();
    private final int sugPort = unusedUdpPort();
    private volatile UnaryOperator<InetSocketAddress> translation = UnaryOperator.identity();
    private final AtomicInteger statusReads = new AtomicInteger();
    private final RecordingListener listener = new RecordingListener();
    private final TestConfig config =
            new TestConfig()
                    .with(ConfigItem.MODE, "HTTP")
                    .with(ConfigItem.HTTP_PORT, unusedTcpPort())
                    .with(ConfigItem.SUG_PORT, sugPort)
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
        assertThreadsEnd("HttpClient-");
    }

    @Test
    @DisabledOnOs(OS.MAC)
    void relaysThroughNatUntilServerCloses() throws Exception {
        try (FakeNat nat = new FakeNat(sugPort);
                SugServer server = server()) {
            translation = nat::translate;
            server.start();
            try (SugClient client = client()) {
                InetSocketAddress lan = (InetSocketAddress) minecraft.getLocalSocketAddress();
                assertEquals(
                        new ListedServer(
                                new ServerInfo(
                                        new ServerAddresses(nat.serverGlobal(), lan), status(1)),
                                Optional.empty()),
                        client.list(TARGET));
                List<Thread> notified = new ArrayList<>();
                InetSocketAddress destination =
                        client.connect(TARGET, () -> notified.add(Thread.currentThread()));
                assertEquals(List.of(Thread.currentThread()), notified);
                relayUntilClosed(server, destination, nat.clientGlobal().getAddress());
            }
            assertThreadsEnd("sug-");
        }
        assertEquals(List.of(), List.copyOf(listener.failedClients));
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
            assertEquals(List.of(), List.copyOf(listener.failedClients));
        }
    }

    @Test
    void refreshesAddressesEvenAfterFailureAndStatusOnEveryRequest() throws Exception {
        config.with(ConfigItem.SERVERINFO_INTERVAL, "20ms");
        AtomicInteger port = new AtomicInteger(1);
        try (SugServer server = server();
                HttpClient http = HttpClient.newHttpClient()) {
            server.start();
            HttpClientSignaling signaling =
                    new HttpClientSignaling(http, tunnel(), Optional.empty());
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
        assertEquals(List.of(), List.copyOf(listener.httpListening));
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
        assertEquals(List.of(), List.copyOf(listener.httpListening));
    }

    /** 受け付けをやめても中継は続き, サーバを閉じると送り残しまで届く. */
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
                assertArrayEquals(MESSAGE, onServer.getInputStream().readNBytes(MESSAGE.length));
                onServer.getOutputStream().write(MESSAGE);
            }
            server.close();
            assertArrayEquals(MESSAGE, player.getInputStream().readAllBytes());
        }
    }

    /** SRV_USモードの処理を呼べば失敗する. */
    private SugServer server() {
        return new SugServer(
                config,
                null,
                minecraft.getLocalPort(),
                () -> status(statusReads.incrementAndGet()),
                connectionId -> true,
                listener,
                client -> true);
    }

    /** 1から数えて, 指定した回数目に読んだstatus. */
    private static Optional<String> status(int count) {
        return Optional.of("{\"count\":" + count + "}");
    }

    private SugClient client() throws InterruptedException {
        return TestSugClients.create(config, tunnel());
    }

    /** トンネルの代わりに, 待ち受けているアドレスを直接使う. */
    private URI tunnel() throws InterruptedException {
        InetSocketAddress listening = listener.httpListening.take();
        assertEquals("127.0.0.1", listening.getAddress().getHostAddress());
        return URI.create("http://127.0.0.1:" + listening.getPort() + "/");
    }

    /** サーバだけを, クライアントと違うグローバルIPに見せる. */
    private InetSocketAddress withOtherServerIp(InetSocketAddress source) {
        return source.getPort() == sugPort ? new InetSocketAddress("203.0.113.1", sugPort) : source;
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

    private static int unusedTcpPort() throws IOException {
        try (ServerSocket socket = new ServerSocket(0, 0, InetAddress.getByName("127.0.0.1"))) {
            return socket.getLocalPort();
        }
    }

    /** ソケットの読み取りはinterruptできないので, 失敗したときに止まらないようにする. */
    private static Socket withTimeout(Socket socket) throws IOException {
        socket.setSoTimeout(4000);
        return socket;
    }
}
