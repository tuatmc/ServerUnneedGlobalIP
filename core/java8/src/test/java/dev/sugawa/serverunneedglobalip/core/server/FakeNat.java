package dev.sugawa.serverunneedglobalip.core.server;

import dev.sugawa.serverunneedglobalip.core.DaemonThreads;
import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetSocketAddress;
import java.net.SocketAddress;
import java.util.function.IntSupplier;

/**
 * UDP relay between the server and the client. Makes packets look as if they came from the global
 * address of the peer.
 */
final class FakeNat implements AutoCloseable {
    private final DatagramSocket serverSide =
            new DatagramSocket(new InetSocketAddress("127.0.0.2", 0));
    private final DatagramSocket clientSide =
            new DatagramSocket(new InetSocketAddress("127.0.0.3", 0));
    private final IntSupplier serverPort;
    private volatile InetSocketAddress client;

    /** The port is read for each packet, so it can be chosen after the sockets are open. */
    FakeNat(IntSupplier serverPort) throws IOException {
        this.serverPort = serverPort;
        DaemonThreads.start("fake-nat-server", this::forwardToServer);
        DaemonThreads.start("fake-nat-client", this::forwardToClient);
    }

    /** Converts the source of a STUN request to the external address. */
    InetSocketAddress translate(InetSocketAddress source) {
        if (source.equals(server())) {
            return serverGlobal();
        }
        client = source;
        return clientGlobal();
    }

    private InetSocketAddress server() {
        return new InetSocketAddress("127.0.0.1", serverPort.getAsInt());
    }

    InetSocketAddress serverGlobal() {
        return (InetSocketAddress) serverSide.getLocalSocketAddress();
    }

    InetSocketAddress clientGlobal() {
        return (InetSocketAddress) clientSide.getLocalSocketAddress();
    }

    private void forwardToServer() {
        try {
            while (true) {
                forward(receive(serverSide), clientSide, server());
            }
        } catch (IOException e) {
            close();
        }
    }

    private void forwardToClient() {
        try {
            while (true) {
                forward(receive(clientSide), serverSide, client);
            }
        } catch (IOException e) {
            close();
        }
    }

    private static DatagramPacket receive(DatagramSocket socket) throws IOException {
        DatagramPacket packet = new DatagramPacket(new byte[1500], 1500);
        socket.receive(packet);
        return packet;
    }

    private static void forward(DatagramPacket packet, DatagramSocket from, SocketAddress to)
            throws IOException {
        packet.setSocketAddress(to);
        from.send(packet);
    }

    @Override
    public void close() {
        serverSide.close();
        clientSide.close();
    }
}
