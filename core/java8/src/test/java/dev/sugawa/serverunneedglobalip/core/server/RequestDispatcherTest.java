package dev.sugawa.serverunneedglobalip.core.server;

import static org.junit.jupiter.api.Assertions.assertEquals;

import dev.sugawa.serverunneedglobalip.core.relay.PlayerAddresses;
import dev.sugawa.serverunneedglobalip.core.session.SessionConfig;
import dev.sugawa.serverunneedglobalip.core.session.SessionManager;
import dev.sugawa.serverunneedglobalip.core.signaling.http.TestConnectRequests;
import dev.sugawa.serverunneedglobalip.core.stun.FakeStunServer;
import dev.sugawa.serverunneedglobalip.core.stun.NatChecker;
import dev.sugawa.serverunneedglobalip.core.udp.UdpEndpoint;
import java.net.InetSocketAddress;
import java.time.Duration;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import org.junit.jupiter.api.Test;

/** Tests without going through the HTTP rate limit. */
class RequestDispatcherTest {
    private static final Duration LONG = Duration.ofSeconds(4);

    @Test
    void limitsConcurrentRequestsIgnoringDuplicates() throws Exception {
        BlockingQueue<InetSocketAddress> failedClients = new LinkedBlockingQueue<>();
        try (FakeStunServer stun =
                        FakeStunServer.behind(
                                source -> new InetSocketAddress("203.0.113.1", source.getPort()));
                UdpEndpoint endpoint = UdpEndpoint.open(0);
                SessionManager sessions =
                        new SessionManager(endpoint, new SessionConfig(LONG, 3, LONG, LONG))) {
            NatChecker nat = new NatChecker(endpoint, stun.address(), stun.address(), LONG);
            RequestDispatcher dispatcher =
                    new RequestDispatcher(
                            new PlayerConnector(nat, sessions, 1, new PlayerAddresses()),
                            (client, cause) -> failedClients.add(client),
                            client -> true);
            dispatcher.accept(TestConnectRequests.from(client(1)));
            for (int port = 1; port <= RequestDispatcher.MAX_CONCURRENT + 1; port++) {
                dispatcher.accept(TestConnectRequests.from(client(port)));
            }
            assertEquals(client(RequestDispatcher.MAX_CONCURRENT + 1), failedClients.take());
        }
    }

    private static InetSocketAddress client(int port) {
        return new InetSocketAddress("127.0.0.1", port);
    }
}
