package dev.sugawa.serverunneedglobalip.core.srvus;

import com.jcraft.jsch.ChannelShell;
import com.jcraft.jsch.JSch;
import com.jcraft.jsch.JSchException;
import com.jcraft.jsch.JSchHostKeyException;
import com.jcraft.jsch.Session;
import com.jcraft.jsch.SocketFactory;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.time.Duration;

/**
 * One SSH connection to srv.us. Opens a shell, requests forwarding to the HTTP listener, and reads
 * the addresses from the shell output.
 *
 * <p>Disconnecting only closes the sockets, because {@code disconnect} of jsch can block on a
 * write. The receive thread of jsch cleans up the rest.
 */
final class SshConnection implements SrvUsConnection {
    /** Host to connect to. */
    static final String HOST = "srv.us";

    /** Port to connect to. */
    private static final int PORT = 22;

    /** Time to wait for the connection, and for the addresses. */
    private static final Duration TIMEOUT = Duration.ofSeconds(10);

    /**
     * Time without receiving anything before checking the connection. srv.us sends something every
     * 5 seconds. The connection is considered lost when nothing is received for twice this time.
     */
    private static final Duration KEEPALIVE_INTERVAL = Duration.ofSeconds(10);

    /** Port exposed on srv.us. It becomes the number of the URL. */
    private static final int REMOTE_PORT = 1;

    /** jsch instance that holds the key and the host key. */
    private final JSch jsch;

    /** Host key of srv.us. */
    private final HostKeys hostKeys;

    /** User name sent to srv.us. */
    private final String user;

    /** HTTP port to expose. */
    private final int httpPort;

    /** Socket to srv.us. Created in advance so that it can be closed even while connecting. */
    private final Socket socket = new Socket();

    /** Sockets to the HTTP listener. */
    private final HttpSockets httpSockets = new HttpSockets();

    /** Shell output. */
    private final ShellOutput output = new ShellOutput();

    SshConnection(JSch jsch, HostKeys hostKeys, String user, int httpPort) {
        this.jsch = jsch;
        this.hostKeys = hostKeys;
        this.user = user;
        this.httpPort = httpPort;
    }

    /** Connects and exposes the HTTP listener. */
    @Override
    public SrvUsAddresses open() throws SrvUsException {
        try {
            Session session = connect();
            openShell(session);
            requestForwarding(session);
        } catch (JSchHostKeyException e) {
            throw hostKeys.mismatch();
        } catch (JSchException | RuntimeException e) {
            throw new SrvUsException(FailureReason.of(e));
        }
        return output.awaitAddresses(TIMEOUT);
    }

    /** Waits until disconnected. */
    @Override
    public void awaitDisconnected() {
        output.awaitClosed();
    }

    /** Closes the sockets and wakes the waiting threads. */
    @Override
    public void close() {
        closeQuietly(socket);
        httpSockets.close();
        output.close();
    }

    /** Closes the socket, ignoring failures. */
    static void closeQuietly(Socket socket) {
        try {
            socket.close();
        } catch (IOException e) {
            // Nothing can be done about a failure while closing
        }
    }

    /**
     * Connects over SSH. The host key is saved before authentication, so it is reported even on
     * failure.
     */
    private Session connect() throws JSchException {
        boolean known = hostKeys.isKnown();
        Session session = jsch.getSession(user, HOST, PORT);
        session.setConfig("StrictHostKeyChecking", known ? "yes" : "no");
        session.setConfig("PreferredAuthentications", "publickey");
        session.setSocketFactory(new SshSocketFactory());
        session.setDaemonThread(true);
        session.setServerAliveInterval((int) KEEPALIVE_INTERVAL.toMillis());
        session.setServerAliveCountMax(1);
        try {
            session.connect((int) TIMEOUT.toMillis());
        } finally {
            if (!known && hostKeys.isKnown()) {
                hostKeys.reportAccepted();
            }
        }
        return session;
    }

    /**
     * Opens a shell. srv.us disconnects unless forwarding is requested within 1 second, so neither
     * a pty nor {@code connect(int)}, which waits for the reply to the shell request, is used.
     */
    private void openShell(Session session) throws JSchException {
        ChannelShell shell = (ChannelShell) session.openChannel("shell");
        shell.setPty(false);
        shell.setOutputStream(output);
        shell.connect();
    }

    /**
     * Requests forwarding to the HTTP listener. jsch interrupts this thread when the reply arrives,
     * so the interrupt status is cleared.
     */
    private void requestForwarding(Session session) throws JSchException {
        try {
            session.setPortForwardingR(
                    "localhost", REMOTE_PORT, "127.0.0.1", httpPort, httpSockets);
        } finally {
            Thread.interrupted();
        }
    }

    /** Factory that connects to srv.us with the prepared socket. */
    private final class SshSocketFactory implements SocketFactory {
        /** Connects. */
        @Override
        public Socket createSocket(String host, int port) throws IOException {
            socket.connect(new InetSocketAddress(host, port), (int) TIMEOUT.toMillis());
            return socket;
        }

        /** Reads from the socket. */
        @Override
        public InputStream getInputStream(Socket connected) throws IOException {
            return connected.getInputStream();
        }

        /** Writes to the socket. */
        @Override
        public OutputStream getOutputStream(Socket connected) throws IOException {
            return connected.getOutputStream();
        }
    }
}
