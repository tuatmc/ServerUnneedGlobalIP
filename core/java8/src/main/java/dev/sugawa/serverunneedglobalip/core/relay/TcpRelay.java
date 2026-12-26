package dev.sugawa.serverunneedglobalip.core.relay;

import dev.sugawa.serverunneedglobalip.core.DaemonThreads;
import dev.sugawa.serverunneedglobalip.core.LogText;
import dev.sugawa.serverunneedglobalip.core.session.Session;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.Socket;
import java.nio.ByteBuffer;
import java.time.Duration;
import java.util.Arrays;
import java.util.Optional;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * Relays between one TCP connection and a session with two threads, one for reading and one for
 * writing.
 */
final class TcpRelay {
    /** Logger. */
    private static final Logger LOGGER = LogManager.getLogger(TcpRelay.class);

    /** Maximum number of bytes to read from TCP at once. */
    private static final int READ_SIZE = 64 * 1024;

    /** Maximum time to wait for Minecraft to close after writing is finished. */
    private static final Duration LINGER = Duration.ofSeconds(1);

    /** Session to relay. */
    private final Session session;

    /** Connection with Minecraft. */
    private final Socket socket;

    private TcpRelay(Session session, Socket socket) {
        this.session = session;
        this.socket = socket;
    }

    /**
     * Starts the relay. If the session is already disconnected, closes the connection and fails.
     */
    static void start(Session session, Socket socket) throws IOException {
        if (!session.attach(socket)) {
            socket.close();
            throw new IOException("The session is already disconnected");
        }
        TcpRelay relay = new TcpRelay(session, socket);
        Thread reader = DaemonThreads.start("sug-tcp-read", relay::readUntilClosed);
        DaemonThreads.start("sug-tcp-write", () -> relay.writeUntilClosed(reader));
    }

    /**
     * Reads from TCP and sends the data until TCP closes. Treats an abnormal disconnection like
     * EOF.
     */
    private void readUntilClosed() {
        try {
            InputStream in = socket.getInputStream();
            byte[] buffer = new byte[READ_SIZE];
            for (int size = in.read(buffer); size >= 0; size = in.read(buffer)) {
                session.write(ByteBuffer.wrap(Arrays.copyOf(buffer, size)));
            }
        } catch (IOException e) {
            LOGGER.debug("Stopped reading from TCP: {}", LogText.of(session.peer()), e);
        } finally {
            session.finish();
        }
    }

    /**
     * Writes received data until the session is disconnected, then closes TCP and discards the
     * session.
     */
    private void writeUntilClosed(Thread reader) {
        try {
            writeAndClose(reader);
        } catch (IOException e) {
            LOGGER.debug("Stopped writing to TCP: {}", LogText.of(session.peer()), e);
            discardUntilClosed();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } finally {
            session.release();
        }
    }

    /**
     * Writes until the session is disconnected and waits for the reader. TCP is closed when this
     * returns, also on failure.
     */
    private void writeAndClose(Thread reader) throws IOException, InterruptedException {
        try {
            socket.setTcpNoDelay(true);
            writeAll(socket.getOutputStream());
            socket.shutdownOutput();
            reader.join(LINGER.toMillis());
        } finally {
            socket.close();
        }
    }

    /** Writes all received data. */
    private void writeAll(OutputStream out) throws IOException {
        Optional<ByteBuffer> received = session.read();
        while (received.isPresent()) {
            ByteBuffer data = received.get();
            out.write(data.array(), data.arrayOffset() + data.position(), data.remaining());
            received = session.read();
        }
    }

    /**
     * Finishes sending because writing is no longer possible, and drops received data until the
     * session is disconnected.
     */
    private void discardUntilClosed() {
        session.finish();
        boolean received;
        do {
            received = session.read().isPresent();
        } while (received);
    }
}
