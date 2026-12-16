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

/** IPv4のUDPソケットと受信スレッドを1つずつ持ち, 受信したものをhandlerに順に渡す. */
public final class UdpEndpoint implements Closeable {
    /** ロガー. */
    private static final Logger LOGGER = LoggerFactory.getLogger(UdpEndpoint.class);

    /** UDPで受信しうる最大の長さ. */
    private static final int MAX_DATAGRAM_SIZE = 65_535;

    /** 要求する受信バッファの大きさ. 未ACK上限の8MiBの半分で, 数MBの集中送信を受け止める. */
    private static final int RECEIVE_BUFFER_BYTES = 4 * 1024 * 1024;

    /** 待ち受けるアドレス. 省略するとJVMの設定によってIPv6になり, IPv4のソケットで使えない. */
    private static final String IPV4_WILDCARD = "0.0.0.0";

    /** 送受信に使うチャネル. */
    private final DatagramChannel channel;

    /** DFビットを立てられたか. */
    private final boolean dontFragment;

    /** 登録順に呼ぶhandler. */
    private final List<DatagramHandler> handlers = new CopyOnWriteArrayList<>();

    private UdpEndpoint(DatagramChannel channel, boolean dontFragment) {
        this.channel = channel;
        this.dontFragment = dontFragment;
    }

    /** ポートを開いて受信を始める. 0ならOSが割り当てる. */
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

    /** 受信バッファを広げる. OSの上限で切り詰められたらINFOを出し, 失敗したら警告し, 設定できなくても起動は続ける. */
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

    /** 対応していればDFビットを立てる. */
    private static boolean enableDontFragment(DatagramChannel channel) throws IOException {
        if (!channel.supportedOptions().contains(ExtendedSocketOptions.IP_DONTFRAGMENT)) {
            return false;
        }
        channel.setOption(ExtendedSocketOptions.IP_DONTFRAGMENT, true);
        return true;
    }

    /** handlerを末尾に登録する. */
    public void addHandler(DatagramHandler handler) {
        handlers.add(handler);
    }

    /** 送信する. interruptされたスレッドから呼ぶとソケットが閉じるので, 呼ぶスレッドをinterruptしない. */
    public void send(ByteBuffer data, InetSocketAddress to) throws IOException {
        channel.send(data, to);
    }

    /** DFビットを立てられたか. */
    public boolean dontFragment() {
        return dontFragment;
    }

    /** ソケットを閉じて受信を止める. 受信スレッドの終了を待たないので, 直後は同じポートを開けないことがある. */
    @Override
    public void close() throws IOException {
        channel.close();
    }

    /** 閉じるまで受信を続ける. 想定外に終わるときもソケットを閉じる. */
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

    /** 1つ受信してhandlerに渡す. */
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

    /** 届いた長さの新しいバッファに写す. */
    private static ByteBuffer copyOf(ByteBuffer received) {
        return ByteBuffer.allocate(received.remaining()).put(received).flip();
    }

    /** 処理されるまでhandlerを順に呼ぶ. */
    private void dispatch(InetSocketAddress from, ByteBuffer data) {
        for (DatagramHandler handler : handlers) {
            if (handleSafely(handler, from, data.duplicate())) {
                return;
            }
        }
    }

    /** handlerの失敗で受信スレッドを止めない. */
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
