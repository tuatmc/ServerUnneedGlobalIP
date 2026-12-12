package dev.sugawa.serverunneedglobalip.core.stun;

import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.SocketAddress;
import java.nio.ByteBuffer;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;

/** loopbackで要求を受け, 決められた応答を返すSTUNサーバ. */
final class FakeStunServer implements AutoCloseable {
    /** 受信に使うソケット. */
    private final DatagramSocket socket =
            new DatagramSocket(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0));

    /** 要求の送信元. */
    private final Set<SocketAddress> clients = ConcurrentHashMap.newKeySet();

    /** 要求から応答の並びを作る. */
    private final Function<ByteBuffer, List<ByteBuffer>> responder;

    FakeStunServer(Function<ByteBuffer, List<ByteBuffer>> responder) throws IOException {
        this.responder = responder;
        Thread.ofPlatform().daemon().start(this::serve);
    }

    /** 設定に書く形のアドレス. */
    String address() {
        return "127.0.0.1:" + socket.getLocalPort();
    }

    /** これまでの要求の送信元. */
    Set<SocketAddress> clients() {
        return clients;
    }

    /** 閉じるまで応答する. */
    private void serve() {
        try {
            while (true) {
                DatagramPacket request = new DatagramPacket(new byte[1500], 1500);
                socket.receive(request);
                clients.add(request.getSocketAddress());
                ByteBuffer data = ByteBuffer.wrap(request.getData(), 0, request.getLength());
                for (ByteBuffer response : responder.apply(data)) {
                    byte[] bytes = response.array();
                    socket.send(
                            new DatagramPacket(bytes, bytes.length, request.getSocketAddress()));
                }
            }
        } catch (IOException e) {
            socket.close();
        }
    }

    @Override
    public void close() {
        socket.close();
    }
}
