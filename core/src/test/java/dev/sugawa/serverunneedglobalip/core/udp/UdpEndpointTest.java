package dev.sugawa.serverunneedglobalip.core.udp;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.SocketAddress;
import java.nio.ByteBuffer;
import java.time.Duration;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import org.junit.jupiter.api.AutoClose;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** 受信スレッドが止まる条件と止まらない条件を確かめる. */
class UdpEndpointTest {
    /** 通信相手. */
    @AutoClose
    private final DatagramSocket peer =
            new DatagramSocket(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0));

    /** 試す対象. */
    @AutoClose private final UdpEndpoint endpoint = UdpEndpoint.open(0);

    /** 相手から見た対象のアドレス. */
    private SocketAddress endpointAddress;

    UdpEndpointTest() throws Exception {}

    @BeforeEach
    void learnEndpointAddress() throws Exception {
        endpoint.send(ByteBuffer.allocate(1), (InetSocketAddress) peer.getLocalSocketAddress());
        DatagramPacket packet = new DatagramPacket(new byte[1], 1);
        peer.receive(packet);
        endpointAddress = packet.getSocketAddress();
    }

    @Test
    void keepsReceivingIndependentBuffersAfterHandlerFailure() throws Exception {
        BlockingQueue<ByteBuffer> received = new LinkedBlockingQueue<>();
        endpoint.addHandler((from, data) -> {
            data.position(data.limit());
            throw new IllegalStateException("test");
        });
        endpoint.addHandler((from, data) -> received.add(data));

        sendToEndpoint(new byte[] {1, 2, 3});
        sendToEndpoint(new byte[] {4});

        ByteBuffer first = received.take();
        ByteBuffer second = received.take();
        assertArrayEquals(new byte[] {1, 2, 3}, remainingBytes(first));
        assertArrayEquals(new byte[] {4}, remainingBytes(second));
    }

    @Test
    void closeStopsBlockedReceiveThread() throws Exception {
        BlockingQueue<Thread> receiveThread = new LinkedBlockingQueue<>();
        endpoint.addHandler((from, data) -> receiveThread.add(Thread.currentThread()));
        sendToEndpoint(new byte[] {1});
        Thread thread = receiveThread.take();

        endpoint.close();

        assertTrue(thread.join(Duration.ofSeconds(2)));
    }

    /** 対象に1つ送る. */
    private void sendToEndpoint(byte[] bytes) throws Exception {
        peer.send(new DatagramPacket(bytes, bytes.length, endpointAddress));
    }

    /** 残りを取り出す. */
    private static byte[] remainingBytes(ByteBuffer data) {
        byte[] bytes = new byte[data.remaining()];
        data.get(bytes);
        return bytes;
    }
}
