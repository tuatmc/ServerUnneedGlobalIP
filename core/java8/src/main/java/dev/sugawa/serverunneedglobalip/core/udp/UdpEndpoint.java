package dev.sugawa.serverunneedglobalip.core.udp;

import java.io.Closeable;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.StandardProtocolFamily;
import java.net.StandardSocketOptions;
import java.nio.ByteBuffer;
import java.nio.channels.DatagramChannel;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import jdk.net.ExtendedSocketOptions;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Endpoint with one IPv4 UDP socket and one receive thread. Passes received data to the handlers in
 * order.
 */
public final class UdpEndpoint implements Closeable {
    /** Logger. */
    private static final Logger LOGGER = LoggerFactory.getLogger(UdpEndpoint.class);

    /** Maximum length that UDP can receive. */
    private static final int MAX_DATAGRAM_SIZE = 65_535;

    /**
     * Receive buffer size to request. Half of the 8 MiB limit on unacknowledged data, to absorb
     * bursts of several MB.
     */
    private static final int RECEIVE_BUFFER_BYTES = 4 * 1024 * 1024;

    /**
     * Address to listen on. If omitted, it can become IPv6 depending on the JVM settings, which an
     * IPv4 socket cannot use.
     */
    private static final String IPV4_WILDCARD = "0.0.0.0";

    /** Channel used to send and receive. */
    private final DatagramChannel channel;

    /** Whether the DF bit was set. */
    private final boolean dontFragment;

    /** Handlers, called in order of registration. */
    private final List<DatagramHandler> handlers = new CopyOnWriteArrayList<>();

    private UdpEndpoint(DatagramChannel channel, boolean dontFragment) {
        this.channel = channel;
        this.dontFragment = dontFragment;
    }

    /** Opens the port and starts receiving. The OS assigns a port if it is 0. */
    public static UdpEndpoint open(int port) throws IOException {
        DatagramChannel channel = DatagramChannel.open(StandardProtocolFamily.INET);
        try {
            boolean dontFragment = enableDontFragment(channel);
            enlargeReceiveBuffer(channel);
            channel.bind(new InetSocketAddress(IPV4_WILDCARD, port));
            UdpEndpoint endpoint = new UdpEndpoint(channel, dontFragment);
            Thread.ofPlatform().name("sug-udp-receive").daemon().start(endpoint::receiveLoop);
            return endpoint;
        } catch (IOException | RuntimeException e) {
            channel.close();
            throw e;
        }
    }

    /**
     * Enlarges the receive buffer. Logs at INFO if the OS limit cuts it short, and a warning on
     * failure. Startup continues even if it cannot be set.
     */
    private static void enlargeReceiveBuffer(DatagramChannel channel) {
        try {
            channel.setOption(StandardSocketOptions.SO_RCVBUF, RECEIVE_BUFFER_BYTES);
            int actual = channel.getOption(StandardSocketOptions.SO_RCVBUF);
            if (actual < RECEIVE_BUFFER_BYTES) {
                LOGGER.info(
                        "Requested a UDP receive buffer of {} bytes, but it was limited to {}"
                                + " bytes. On Linux, increase net.core.rmem_max",
                        RECEIVE_BUFFER_BYTES,
                        actual);
            }
        } catch (IOException | RuntimeException e) {
            LOGGER.warn("Failed to set the UDP receive buffer size", e);
        }
    }

    /** Sets the DF bit if supported. */
    private static boolean enableDontFragment(DatagramChannel channel) throws IOException {
        if (!channel.supportedOptions().contains(ExtendedSocketOptions.IP_DONTFRAGMENT)) {
            return false;
        }
        channel.setOption(ExtendedSocketOptions.IP_DONTFRAGMENT, true);
        return true;
    }

    /** Registers a handler at the end. */
    public void addHandler(DatagramHandler handler) {
        handlers.add(handler);
    }

    /**
     * Sends the data. Calling this from an interrupted thread closes the socket, so do not
     * interrupt the calling threads.
     */
    public void send(ByteBuffer data, InetSocketAddress to) throws IOException {
        channel.send(data, to);
    }

    /** Returns whether the DF bit was set. */
    public boolean dontFragment() {
        return dontFragment;
    }

    /**
     * Closes the socket and stops receiving. Does not wait for the receive thread to end, so the
     * same port may not be available right afterwards.
     */
    @Override
    public void close() throws IOException {
        channel.close();
    }

    /** Keeps receiving until closed. Also closes the socket when it ends unexpectedly. */
    private void receiveLoop() {
        try (channel) {
            ByteBuffer buffer = ByteBuffer.allocateDirect(MAX_DATAGRAM_SIZE);
            while (channel.isOpen()) {
                receiveOne(buffer);
            }
        } catch (IOException e) {
            LOGGER.warn("Failed to close the UDP socket", e);
        }
    }

    /** Receives one datagram and passes it to the handlers. */
    private void receiveOne(ByteBuffer buffer) {
        try {
            InetSocketAddress from = (InetSocketAddress) channel.receive(buffer.clear());
            dispatch(from, copyOf(buffer.flip()));
        } catch (IOException e) {
            if (channel.isOpen()) {
                LOGGER.warn("Failed to receive a UDP packet", e);
            }
        }
    }

    /** Copies the data to a new buffer of the received length. */
    private static ByteBuffer copyOf(ByteBuffer received) {
        return ByteBuffer.allocate(received.remaining()).put(received).flip();
    }

    /** Calls the handlers in order until one handles the data. */
    private void dispatch(InetSocketAddress from, ByteBuffer data) {
        for (DatagramHandler handler : handlers) {
            if (handleSafely(handler, from, data.duplicate())) {
                return;
            }
        }
    }

    /** Keeps a handler failure from stopping the receive thread. */
    private static boolean handleSafely(
            DatagramHandler handler, InetSocketAddress from, ByteBuffer data) {
        try {
            return handler.handle(from, data);
        } catch (RuntimeException | Error e) {
            LOGGER.error("Failed to handle {} received bytes", data.capacity(), e);
            return false;
        }
    }
}
