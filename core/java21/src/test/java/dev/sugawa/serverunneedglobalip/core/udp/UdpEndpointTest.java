package dev.sugawa.serverunneedglobalip.core.udp;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetSocketAddress;
import java.net.SocketAddress;
import java.nio.ByteBuffer;
import java.time.Duration;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import org.junit.jupiter.api.AutoClose;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Tests which conditions stop the receive thread and which do not. */
class UdpEndpointTest {
    /** Peer. */
    @AutoClose
    private final DatagramSocket peer = new DatagramSocket(new InetSocketAddress("127.0.0.1", 0));

    /** Endpoint under test. */
    @AutoClose private final UdpEndpoint endpoint = UdpEndpoint.open(0);

    /** Address of the endpoint as seen from the peer. */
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

    /** Sends one packet to the endpoint. */
    private void sendToEndpoint(byte[] bytes) throws Exception {
        peer.send(new DatagramPacket(bytes, bytes.length, endpointAddress));
    }

    /** Reads the remaining bytes. */
    private static byte[] remainingBytes(ByteBuffer data) {
        byte[] bytes = new byte[data.remaining()];
        data.get(bytes);
        return bytes;
    }
}
