package dev.sugawa.serverunneedglobalip.core.relay;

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

/** ループバックの実際のUDPを使う片側. */
final class SugPeer implements AutoCloseable {
    final SessionManager manager;
    final InetSocketAddress address;
    private final UdpEndpoint endpoint;

    SugPeer(SessionConfig config) throws IOException {
        endpoint = UdpEndpoint.open(0);
        manager = new SessionManager(endpoint, config);
        address = learnAddress();
    }

    /** 1つ送って, 相手から見えるアドレスを調べる. */
    private InetSocketAddress learnAddress() throws IOException {
        try (DatagramSocket probe = new DatagramSocket(Loopback.port(0))) {
            endpoint.send(
                    ByteBuffer.allocate(1), (InetSocketAddress) probe.getLocalSocketAddress());
            DatagramPacket packet = new DatagramPacket(new byte[1], 1);
            probe.receive(packet);
            return (InetSocketAddress) packet.getSocketAddress();
        }
    }

    /** 両側から同時に接続する. */
    static Link link(SugPeer server, SugPeer client) throws Exception {
        FutureTask<Session> serverSide =
                new FutureTask<>(() -> server.manager.connect(client.address, Role.SERVER));
        Thread.ofPlatform().daemon().start(serverSide);
        Session clientSide = client.manager.connect(server.address, Role.CLIENT);
        return new Link(serverSide.get(), clientSide);
    }

    @Override
    public void close() throws IOException {
        endpoint.close();
    }

    /** 確立した接続の両側. */
    record Link(Session server, Session client) {}
}
