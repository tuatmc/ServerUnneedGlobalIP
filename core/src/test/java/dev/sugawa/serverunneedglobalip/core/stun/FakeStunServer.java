package dev.sugawa.serverunneedglobalip.core.stun;

import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetSocketAddress;
import java.net.SocketAddress;
import java.nio.ByteBuffer;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.function.UnaryOperator;

/** loopbackで要求を受け, 決められた応答を返すSTUNサーバ. */
public final class FakeStunServer implements AutoCloseable {
    /** 受信に使うソケット. */
    private final DatagramSocket socket = new DatagramSocket(new InetSocketAddress("127.0.0.1", 0));

    /** 要求の送信元. */
    private final Set<SocketAddress> clients = ConcurrentHashMap.newKeySet();

    /** 要求の送信元と要求から応答の並びを作る. */
    private final BiFunction<InetSocketAddress, ByteBuffer, List<ByteBuffer>> responder;

    FakeStunServer(Function<ByteBuffer, List<ByteBuffer>> responder) throws IOException {
        this((client, request) -> responder.apply(request));
    }

    private FakeStunServer(BiFunction<InetSocketAddress, ByteBuffer, List<ByteBuffer>> responder)
            throws IOException {
        this.responder = responder;
        Thread.ofPlatform().daemon().start(this::serve);
    }

    /** 要求の送信元を, NATの外側から見たアドレスに変換して返す. */
    public static FakeStunServer behind(UnaryOperator<InetSocketAddress> nat) throws IOException {
        return new FakeStunServer(
                (client, request) -> List.of(success(request, nat.apply(client))));
    }

    /** アドレスをXOR-MAPPED-ADDRESSで返す応答を作る. */
    private static ByteBuffer success(ByteBuffer request, InetSocketAddress mapped) {
        int cookie = request.getInt(4);
        int address = ByteBuffer.wrap(mapped.getAddress().getAddress()).getInt();
        return ByteBuffer.allocate(32)
                .putInt(0x0101000c)
                .put(request.slice(4, 16))
                .putInt(0x00200008)
                .putShort((short) 1)
                .putShort((short) (mapped.getPort() ^ cookie >>> 16))
                .putInt(address ^ cookie);
    }

    /** 設定に書く形のアドレス. */
    public String address() {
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
                InetSocketAddress client = (InetSocketAddress) request.getSocketAddress();
                clients.add(client);
                ByteBuffer data = ByteBuffer.wrap(request.getData(), 0, request.getLength());
                for (ByteBuffer response : responder.apply(client, data)) {
                    byte[] bytes = response.array();
                    socket.send(new DatagramPacket(bytes, bytes.length, client));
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
