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
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Sockets that connect the connections arriving at srv.us to the HTTP listener. Anyone can connect,
 * so their number and the amount received are limited.
 *
 * <p>jsch writes the received data of all connections on a single thread. If a write blocks on a
 * connection that HTTP does not read, the other connections and the SSH responses block too, so the
 * amount one connection receives is limited to what always fits in the send buffer.
 */
final class HttpSockets implements SocketFactory, Closeable {
    /** Maximum number of sockets open at the same time. */
    static final int MAX_SOCKETS = 64;

    /**
     * Maximum amount received on one connection. One request is under 1 KiB, so this is enough even
     * for a reused connection.
     */
    static final int MAX_RECEIVED_BYTES = 64 * 1024;

    /** Time to wait for the connection to the HTTP listener. */
    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(5);

    /** Open sockets. */
    private final Set<Socket> sockets = new HashSet<>();

    /** Whether this is closed. */
    private boolean closed;

    /** Connects. Fails if the limit is reached or after closing. */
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

    /** Reads from the socket. */
    @Override
    public InputStream getInputStream(Socket socket) throws IOException {
        return socket.getInputStream();
    }

    /** Writes to the socket. */
    @Override
    public OutputStream getOutputStream(Socket socket) throws IOException {
        return socket.getOutputStream();
    }

    /** Closes all sockets and makes no more connections. */
    @Override
    public void close() {
        List<Socket> remaining;
        synchronized (this) {
            closed = true;
            remaining = new ArrayList<>(sockets);
        }
        remaining.forEach(SshConnection::closeQuietly);
    }

    /** Counts the socket. */
    private synchronized void add(Socket socket) throws IOException {
        if (closed || sockets.size() >= MAX_SOCKETS) {
            throw new IOException("No more connections can be accepted");
        }
        sockets.add(socket);
    }

    /**
     * Removes the socket from the count. jsch closes one socket twice, so the second call does
     * nothing.
     */
    private synchronized void remove(Socket socket) {
        sockets.remove(socket);
    }

    /** Socket that is removed from the count when closed and limits the amount received. */
    private final class TrackedSocket extends Socket {
        /** Writes to the HTTP listener. */
        @Override
        public OutputStream getOutputStream() throws IOException {
            return new LimitedOutputStream(super.getOutputStream());
        }

        /**
         * Ignores jsch enabling this option. If small writes were sent one by one, the send buffer
         * would fill up and block before the limit is reached.
         */
        @Override
        public void setTcpNoDelay(boolean on) {}

        /** Closes the socket. */
        @Override
        public void close() throws IOException {
            try {
                super.close();
            } finally {
                remove(this);
            }
        }
    }

    /**
     * Stream that fails when more than the limit is written. jsch closes the connection on failure.
     */
    private static final class LimitedOutputStream extends FilterOutputStream {
        /** Remaining bytes that can be written. */
        private int remaining = MAX_RECEIVED_BYTES;

        LimitedOutputStream(OutputStream out) {
            super(out);
        }

        /** Writes one byte. */
        @Override
        public void write(int value) throws IOException {
            write(new byte[] {(byte) value}, 0, 1);
        }

        /** Writes several bytes at once. */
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
