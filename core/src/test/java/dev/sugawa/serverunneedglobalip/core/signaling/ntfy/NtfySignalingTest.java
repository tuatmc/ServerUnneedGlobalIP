package dev.sugawa.serverunneedglobalip.core.signaling.ntfy;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.sugawa.serverunneedglobalip.core.signaling.ConnectRequest;
import dev.sugawa.serverunneedglobalip.core.signaling.GameVersion;
import dev.sugawa.serverunneedglobalip.core.signaling.ResponseTimeoutException;
import dev.sugawa.serverunneedglobalip.core.signaling.ServerInfo;
import dev.sugawa.serverunneedglobalip.core.signaling.ServerInfoNotFoundException;
import dev.sugawa.serverunneedglobalip.core.signaling.SignalingException;
import dev.sugawa.serverunneedglobalip.core.signaling.SignalingLimitException;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.http.HttpClient;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class NtfySignalingTest {
    private static final InetSocketAddress CLIENT = new InetSocketAddress("198.51.100.5", 50000);
    private static final InetSocketAddress SERVER = new InetSocketAddress("203.0.113.10", 8080);
    private static final ServerInfo INFO =
            new ServerInfo(
                    SERVER,
                    new InetSocketAddress("192.168.1.10", 25565),
                    "§aようこそ\n§7\"建築\"サーバです",
                    new GameVersion("26.3", 777));
    private static final ReconnectPolicy SHORT_IDLE =
            new ReconnectPolicy(
                    Duration.ofMillis(100), Duration.ofMillis(10), Duration.ofMillis(20));

    private final HttpClient http = HttpClient.newHttpClient();
    private final BlockingQueue<InetSocketAddress> requests = new LinkedBlockingQueue<>();
    private FakeNtfy ntfy;
    private NtfyClientSignaling client;

    @BeforeEach
    void startNtfy() throws IOException {
        ntfy = new FakeNtfy();
        client = new NtfyClientSignaling(http, ntfy.uri(), FakeNtfy.TOPIC);
    }

    @AfterEach
    void stopNtfy() {
        client.close();
        ntfy.close();
    }

    @Test
    void fetchesLatestServerInfo() throws SignalingException {
        assertThrows(ServerInfoNotFoundException.class, client::fetchServerInfo);
        ntfy.add(0, "serverinfo", "{}");
        try (NtfyServerSignaling server = server(ReconnectPolicy.DEFAULT)) {
            server.publish(INFO);
        }
        ntfy.add(0, "request", "198.51.100.5:50000");

        assertEquals(INFO, client.fetchServerInfo());
    }

    @Test
    void exchangesAddressesDespiteInvalidRequests() throws SignalingException {
        try (NtfyServerSignaling server = server(ReconnectPolicy.DEFAULT)) {
            server.start(
                    INFO,
                    request -> {
                        ntfy.add(0, "response,198.51.100.5:50000", "example.com:1");
                        respond(request);
                    });
            for (String body : List.of("localhost:1", "256.0.0.1:1", "1.2.3.4:0", "", "[")) {
                ntfy.add(0, "request", body);
            }
            ntfy.add(0, "request", "1".repeat(1_000_000));

            assertEquals(SERVER, client.request(CLIENT, Duration.ofSeconds(3)));
        }
        assertEquals(List.of(CLIENT), List.copyOf(requests));
    }

    @Test
    void reportsMissingResponse() {
        assertThrows(
                ResponseTimeoutException.class,
                () -> client.request(CLIENT, Duration.ofMillis(50)));
    }

    @Test
    void reportsLimit() {
        ntfy.limit();
        try (NtfyServerSignaling server = server(ReconnectPolicy.DEFAULT)) {
            assertThrows(SignalingLimitException.class, () -> server.start(INFO, this::respond));
        }
    }

    @Test
    void reconnectsAfterSilenceAndStopsOnClose() throws Exception {
        NtfyServerSignaling server = server(SHORT_IDLE);
        server.start(INFO, this::respond);
        ntfy.add(60, "request", "198.51.100.6:50000");
        ntfy.add(0, "request", "198.51.100.5:50000");
        assertEquals(CLIENT, requests.take());
        Thread subscription = subscriptionThread();

        while (ntfy.subscribedSince().size() < 3) {
            Thread.sleep(10);
        }
        ntfy.add(0, "request", "203.0.113.10:8080");

        assertEquals(SERVER, requests.take());
        assertEquals("id0", ntfy.subscribedSince().get(0));
        assertFalse(ntfy.subscribedSince().get(2).equals("id0"));
        server.close();
        assertTrue(subscription.join(Duration.ofSeconds(1)));
    }

    private NtfyServerSignaling server(ReconnectPolicy policy) {
        return new NtfyServerSignaling(http, ntfy.uri(), FakeNtfy.TOPIC, policy);
    }

    private void respond(ConnectRequest request) {
        requests.add(request.client());
        try {
            request.respond(SERVER);
        } catch (SignalingException e) {
            throw new IllegalStateException(e);
        }
    }

    private static Thread subscriptionThread() {
        return Thread.getAllStackTraces().keySet().stream()
                .filter(thread -> thread.getName().equals("sug-ntfy-subscription"))
                .findFirst()
                .orElseThrow();
    }
}
