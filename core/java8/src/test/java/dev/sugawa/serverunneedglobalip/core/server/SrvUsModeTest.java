package dev.sugawa.serverunneedglobalip.core.server;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.sugawa.serverunneedglobalip.core.config.ConfigItem;
import dev.sugawa.serverunneedglobalip.core.srvus.SrvUsAddresses;
import dev.sugawa.serverunneedglobalip.core.srvus.SrvUsListener;
import dev.sugawa.serverunneedglobalip.core.srvus.SshKey;
import dev.sugawa.serverunneedglobalip.core.stun.FakeStunServer;
import java.io.Closeable;
import java.io.IOException;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.function.UnaryOperator;
import org.junit.jupiter.api.AutoClose;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Tests that the default mode reuses the key and reports the exposed address. */
class SrvUsModeTest {
    private static final String KEY = "./config/ServerUnneedGlobalIP/ecdsa";
    private static final List<String> HASH_ONLY = Arrays.asList("hash.srv.us");
    private static final List<String> WITH_USER = Arrays.asList("user.gh.srv.us", "hash.srv.us");

    @TempDir Path gameDirectory;
    @AutoClose private final FakeStunServer stun = FakeStunServer.behind(UnaryOperator.identity());
    private final RecordingListener listener = new RecordingListener();
    private final FakeTunnel tunnel = new FakeTunnel();
    private final TestConfig config =
            new TestConfig()
                    .with(ConfigItem.STUN1, stun.address())
                    .with(ConfigItem.STUN2, stun.address())
                    .with(ConfigItem.GENERATE_KEY_TYPE, "ECDSA");

    SrvUsModeTest() throws IOException {
        try (ServerSocket tcp = new ServerSocket(0, 0, InetAddress.getByName("127.0.0.1"))) {
            config.with(ConfigItem.HTTP_PORT, tcp.getLocalPort());
        }
    }

    @Test
    void publishesHttpWithSameKeyAfterRestart() throws Exception {
        String firstKey;
        try (SugServer server = server()) {
            server.start();
            assertEquals(KEY, config.get(ConfigItem.KEY));
            firstKey = tunnel.key.publicKey();
            tunnel.listener.onPublished(new SrvUsAddresses(HASH_ONLY));
        }
        assertTrue(tunnel.closedBeforeHttp);

        try (SugServer server = server()) {
            server.start();
            assertEquals(firstKey, tunnel.key.publicKey());
        }
        assertEquals(
                Arrays.asList("published: " + HASH_ONLY), new ArrayList<>(listener.srvUsEvents));
    }

    @Test
    void warnsAboutUnsavedKeyAndMissingUserName() throws Exception {
        config.readOnly = true;
        config.with(ConfigItem.GITHUBLAB_USER, "user");
        try (SugServer server = server()) {
            server.start();
            tunnel.listener.onPublished(new SrvUsAddresses(HASH_ONLY));
            tunnel.listener.onPublished(new SrvUsAddresses(WITH_USER));
        }
        assertEquals(
                Arrays.asList(
                        "key not saved: " + KEY,
                        "published: " + HASH_ONLY,
                        "user name missing: user " + KEY,
                        "published: " + WITH_USER),
                new ArrayList<>(listener.srvUsEvents));
    }

    private SugServer server() throws IOException {
        useUnusedSugPort();
        return new SugServer(
                config,
                new SrvUsMode(gameDirectory, config, tunnel, listener),
                25565,
                Optional::empty,
                connectionId -> true,
                listener,
                client -> true);
    }

    /**
     * Changes the UDP port for each server, because a port may fail to open right after it is
     * closed.
     */
    private void useUnusedSugPort() throws IOException {
        try (DatagramSocket udp = new DatagramSocket(0)) {
            config.with(ConfigItem.SUG_PORT, udp.getLocalPort());
        }
    }

    /** Records what it is given without connecting to srv.us. */
    private static final class FakeTunnel implements TunnelOpener {
        private SshKey key;
        private SrvUsListener listener;
        private boolean closedBeforeHttp;

        @Override
        public Closeable open(
                Path gameDirectory,
                SshKey sshKey,
                String user,
                int httpPort,
                SrvUsListener tunnelListener) {
            key = sshKey;
            listener = tunnelListener;
            return () -> {
                new Socket("127.0.0.1", httpPort).close();
                closedBeforeHttp = true;
            };
        }
    }
}
