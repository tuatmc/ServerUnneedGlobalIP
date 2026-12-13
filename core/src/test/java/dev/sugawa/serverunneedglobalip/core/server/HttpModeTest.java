package dev.sugawa.serverunneedglobalip.core.server;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.sugawa.serverunneedglobalip.core.client.ListedServer;
import dev.sugawa.serverunneedglobalip.core.client.SugClient;
import dev.sugawa.serverunneedglobalip.core.client.TestSugClients;
import dev.sugawa.serverunneedglobalip.core.config.ConfigItem;
import dev.sugawa.serverunneedglobalip.core.signaling.GameVersion;
import dev.sugawa.serverunneedglobalip.core.signaling.ServerInfo;
import dev.sugawa.serverunneedglobalip.core.signaling.ntfy.FakeNtfy;
import dev.sugawa.serverunneedglobalip.core.stun.FakeStunServer;
import java.io.IOException;
import java.net.DatagramSocket;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.URI;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.UnaryOperator;
import org.junit.jupiter.api.AutoClose;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.DisabledOnOs;
import org.junit.jupiter.api.condition.OS;

/** 偽のSTUNで, HTTPモードのサーバとクライアントを通して確かめる. */
class HttpModeTest {
    private static final String HOST = "example.trycloudflare.com";
    private static final GameVersion VERSION = new GameVersion("26.3", 777);
    private static final byte[] MESSAGE = "hello".repeat(1000).getBytes();

    private final Set<Thread> threadsBefore = Thread.getAllStackTraces().keySet();
    private final int sugPort = unusedUdpPort();
    private volatile UnaryOperator<InetSocketAddress> translation = UnaryOperator.identity();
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
    @AutoClose private final FakeNtfy ntfy = new FakeNtfy();

    @AutoClose
    private final FakeStunServer stun = FakeStunServer.behind(source -> translation.apply(source));

    HttpModeTest() throws IOException {
        minecraft.bind(new InetSocketAddress("127.0.0.1", 0));
        config.with(ConfigItem.STUN1, stun.address()).with(ConfigItem.STUN2, stun.address());
    }

    @Test
    @DisabledOnOs(OS.MAC)
    void relaysThroughNatWithoutNtfy() throws Exception {
        try (FakeNat nat = new FakeNat(sugPort);
                SugServer server =
                        new SugServer(
                                config,
                                minecraft.getLocalPort(),
                                () -> "motd",
                                VERSION,
                                listener,
                                ntfy.uri(),
                                client -> true)) {
            translation = nat::translate;
            server.start();
            InetSocketAddress listening = listener.httpListening.take();
            assertEquals("127.0.0.1", listening.getAddress().getHostAddress());
            URI tunnel = URI.create("http://127.0.0.1:" + listening.getPort() + "/");
            try (SugClient client = TestSugClients.create(config, ntfy.uri(), tunnel)) {
                InetSocketAddress lan = (InetSocketAddress) minecraft.getLocalSocketAddress();
                assertEquals(
                        new ListedServer(
                                new ServerInfo(nat.serverGlobal(), lan, "motd", VERSION),
                                Optional.empty()),
                        client.list(HOST));
                relay(client.connect(HOST, () -> {}));
            }
            server.stopAccepting();
        }
        assertEquals(List.of(), ntfy.bodies("serverinfo"));
        assertEquals(List.of(), List.copyOf(listener.addresses));
        assertEquals(Map.of(), config.saved);
        assertEquals(List.of(), List.copyOf(listener.failedClients));
        assertThreadsEnd();
    }

    private void relay(InetSocketAddress destination) throws IOException {
        try (Socket player =
                        withTimeout(new Socket(destination.getAddress(), destination.getPort()));
                Socket onServer = withTimeout(minecraft.accept())) {
            player.getOutputStream().write(MESSAGE);
            assertArrayEquals(MESSAGE, onServer.getInputStream().readNBytes(MESSAGE.length));
        }
    }

    private void assertThreadsEnd() throws InterruptedException {
        for (Thread thread : Thread.getAllStackTraces().keySet()) {
            if (!threadsBefore.contains(thread) && thread.getName().startsWith("sug-")) {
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
        try (ServerSocket socket =
                new ServerSocket(0, 0, java.net.InetAddress.getByName("127.0.0.1"))) {
            return socket.getLocalPort();
        }
    }

    private static Socket withTimeout(Socket socket) throws IOException {
        socket.setSoTimeout(4000);
        return socket;
    }
}
