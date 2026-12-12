package dev.sugawa.serverunneedglobalip.core.server;

import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetSocketAddress;
import java.net.SocketAddress;

/** サーバとクライアントの間に入り, 互いに相手のグローバルのアドレスから届いたように見せるUDPの中継. */
final class FakeNat implements AutoCloseable {
    private final DatagramSocket serverSide =
            new DatagramSocket(new InetSocketAddress("127.0.0.2", 0));
    private final DatagramSocket clientSide =
            new DatagramSocket(new InetSocketAddress("127.0.0.3", 0));
    private final InetSocketAddress server;
    private volatile InetSocketAddress client;

    FakeNat(int serverPort) throws IOException {
        server = new InetSocketAddress("127.0.0.1", serverPort);
        Thread.ofPlatform().daemon().start(this::forwardToServer);
        Thread.ofPlatform().daemon().start(this::forwardToClient);
    }

    /** STUNの要求の送信元を, 外側のアドレスに変換する. */
    InetSocketAddress translate(InetSocketAddress source) {
        if (source.equals(server)) {
            return serverGlobal();
        }
        client = source;
        return clientGlobal();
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
                forward(receive(serverSide), clientSide, server);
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
