package dev.sugawa.serverunneedglobalip.core.stun;

import dev.sugawa.serverunneedglobalip.core.DaemonThreads;
import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetSocketAddress;
import java.net.SocketAddress;
import java.nio.ByteBuffer;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.function.UnaryOperator;

/** STUN server that receives requests on the loopback address and returns predefined responses. */
public final class FakeStunServer implements AutoCloseable {
    /** Socket used to receive. */
    private final DatagramSocket socket = new DatagramSocket(new InetSocketAddress("127.0.0.1", 0));

    /** Sources of the requests. */
    private final Set<SocketAddress> clients = ConcurrentHashMap.newKeySet();

    /** Creates the list of responses from the source of the request and the request. */
    private final BiFunction<InetSocketAddress, ByteBuffer, List<ByteBuffer>> responder;

    FakeStunServer(Function<ByteBuffer, List<ByteBuffer>> responder) throws IOException {
        this((client, request) -> responder.apply(request));
    }

    private FakeStunServer(BiFunction<InetSocketAddress, ByteBuffer, List<ByteBuffer>> responder)
            throws IOException {
        this.responder = responder;
        DaemonThreads.start("fake-stun", this::serve);
    }

    /**
     * Creates a server that responds with the source of the request, converted to the address seen
     * from outside the NAT.
     */
    public static FakeStunServer behind(UnaryOperator<InetSocketAddress> nat) throws IOException {
        return new FakeStunServer(
                (client, request) -> Arrays.asList(success(request, nat.apply(client))));
    }

    /** Creates a response that returns the address in XOR-MAPPED-ADDRESS. */
    private static ByteBuffer success(ByteBuffer request, InetSocketAddress mapped) {
        int cookie = request.getInt(4);
        int address = ByteBuffer.wrap(mapped.getAddress().getAddress()).getInt();
        return ByteBuffer.allocate(32)
                .putInt(0x0101000c)
                .put(cookieAndTransactionId(request))
                .putInt(0x00200008)
                .putShort((short) 1)
                .putShort((short) (mapped.getPort() ^ cookie >>> 16))
                .putInt(address ^ cookie);
    }

    /** Returns the part of the request that a response repeats. */
    static ByteBuffer cookieAndTransactionId(ByteBuffer request) {
        ByteBuffer repeated = request.duplicate();
        repeated.position(4);
        repeated.limit(20);
        return repeated;
    }

    /** Address in the form used in the config. */
    public String address() {
        return "127.0.0.1:" + socket.getLocalPort();
    }

    /** Sources of the requests so far. */
    Set<SocketAddress> clients() {
        return clients;
    }

    /** Responds until closed. */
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
