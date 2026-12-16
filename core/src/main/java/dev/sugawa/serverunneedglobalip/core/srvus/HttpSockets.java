package dev.sugawa.serverunneedglobalip.core.srvus;

import com.jcraft.jsch.SocketFactory;
import java.io.Closeable;
import java.io.FilterOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.time.Duration;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * srv.usに届いた接続をHTTPの待ち受けにつなぐソケット. 誰でも接続できるので, 数と受け取る量を制限する.
 *
 * <p>jschはすべての接続の受信を1本のスレッドで書く. HTTPが読まない接続で書き込みが止まると, 他の接続とSSHの応答も止まるので, 1つの接続が受け取る量を,
 * 必ず送信バッファに収まる量までにする.
 */
final class HttpSockets implements SocketFactory, Closeable {
    /** 同時に開ける数. */
    static final int MAX_SOCKETS = 64;

    /** 1つの接続で受け取る量の上限. 1件の要求は1KiBに満たないので, 使い回した接続でも足りる. */
    static final int MAX_RECEIVED_BYTES = 64 * 1024;

    /** HTTPの待ち受けにつなぐまで待つ時間. */
    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(5);

    /** 開いているソケット. */
    private final Set<Socket> sockets = new HashSet<>();

    /** 閉じたか. */
    private boolean closed;

    /** つなぐ. 上限に達しているか, 閉じた後は失敗する. */
    @Override
    public Socket createSocket(String host, int port) throws IOException {
        Socket socket = new TrackedSocket();
        add(socket);
        try {
            socket.setSendBufferSize(MAX_RECEIVED_BYTES);
            socket.connect(new InetSocketAddress(host, port), (int) CONNECT_TIMEOUT.toMillis());
            return socket;
        } catch (IOException e) {
            socket.close();
            throw e;
        }
    }

    /** ソケットから読む. */
    @Override
    public InputStream getInputStream(Socket socket) throws IOException {
        return socket.getInputStream();
    }

    /** ソケットに書く. */
    @Override
    public OutputStream getOutputStream(Socket socket) throws IOException {
        return socket.getOutputStream();
    }

    /** すべて閉じ, 以後はつながない. */
    @Override
    public void close() {
        List<Socket> remaining;
        synchronized (this) {
            closed = true;
            remaining = List.copyOf(sockets);
        }
        remaining.forEach(SshConnection::closeQuietly);
    }

    /** 数える. */
    private synchronized void add(Socket socket) throws IOException {
        if (closed || sockets.size() >= MAX_SOCKETS) {
            throw new IOException("No more connections can be accepted");
        }
        sockets.add(socket);
    }

    /** 数から除く. jschは1つのソケットを2回閉じるので, 2回目は何もしない. */
    private synchronized void remove(Socket socket) {
        sockets.remove(socket);
    }

    /** 閉じると数から除かれ, 受け取る量を制限するソケット. */
    private final class TrackedSocket extends Socket {
        /** HTTPの待ち受けに書く. */
        @Override
        public OutputStream getOutputStream() throws IOException {
            return new LimitedOutputStream(super.getOutputStream());
        }

        /** jschが有効にするのを無視する. 小さい書き込みを1つずつ送ると, 上限に届く前に送信バッファが埋まって止まる. */
        @Override
        public void setTcpNoDelay(boolean on) {}

        /** 閉じる. */
        @Override
        public void close() throws IOException {
            try {
                super.close();
            } finally {
                remove(this);
            }
        }
    }

    /** 上限を超えて書くと失敗する. 失敗するとjschが接続を閉じる. */
    private static final class LimitedOutputStream extends FilterOutputStream {
        /** 書ける残り. */
        private int remaining = MAX_RECEIVED_BYTES;

        LimitedOutputStream(OutputStream out) {
            super(out);
        }

        /** 1バイトを書く. */
        @Override
        public void write(int value) throws IOException {
            write(new byte[] {(byte) value}, 0, 1);
        }

        /** まとめて書く. */
        @Override
        public void write(byte[] bytes, int offset, int length) throws IOException {
            if (length > remaining) {
                throw new IOException("The receive limit of one connection was exceeded");
            }
            remaining -= length;
            out.write(bytes, offset, length);
        }
    }
}
