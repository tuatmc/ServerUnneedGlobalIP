package dev.sugawa.serverunneedglobalip.core.relay;

import dev.sugawa.serverunneedglobalip.core.DaemonThreads;
import dev.sugawa.serverunneedglobalip.core.session.Role;
import dev.sugawa.serverunneedglobalip.core.session.Session;
import dev.sugawa.serverunneedglobalip.core.session.SessionConfig;
import dev.sugawa.serverunneedglobalip.core.session.SessionManager;
import dev.sugawa.serverunneedglobalip.core.udp.UdpEndpoint;
import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetSocketAddress;
import java.nio.ByteBuffer;
import java.util.concurrent.FutureTask;

/** One side that uses real UDP on the loopback address. */
final class SugPeer implements AutoCloseable {
    final SessionManager manager;
    final InetSocketAddress address;
    private final UdpEndpoint endpoint;

    SugPeer(SessionConfig config) throws IOException {
        endpoint = UdpEndpoint.open(0);
        manager = new SessionManager(endpoint, config);
        address = learnAddress();
    }

    /** Sends one packet to find the address that the peer sees. */
    private InetSocketAddress learnAddress() throws IOException {
        try (DatagramSocket probe = new DatagramSocket(Loopback.port(0))) {
            endpoint.send(
                    ByteBuffer.allocate(1), (InetSocketAddress) probe.getLocalSocketAddress());
            DatagramPacket packet = new DatagramPacket(new byte[1], 1);
            probe.receive(packet);
            return (InetSocketAddress) packet.getSocketAddress();
        }
    }

    /** Connects from both sides at the same time. */
    static Link link(SugPeer server, SugPeer client) throws Exception {
        FutureTask<Session> serverSide =
                new FutureTask<>(() -> server.manager.connect(client.address, Role.SERVER));
        DaemonThreads.start("test-connect", serverSide);
        Session clientSide = client.manager.connect(server.address, Role.CLIENT);
        return new Link(serverSide.get(), clientSide);
    }

    @Override
    public void close() throws IOException {
        endpoint.close();
    }

    /** Both sides of an established connection. */
    static final class Link {
        final Session server;
        final Session client;

        Link(Session server, Session client) {
            this.server = server;
            this.client = client;
        }
    }
}
