package dev.sugawa.serverunneedglobalip.core.relay;

import dev.sugawa.serverunneedglobalip.core.DaemonThreads;
import dev.sugawa.serverunneedglobalip.core.session.Session;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.time.Duration;

/** Relay on the client side. Accepts only one connection from Minecraft. */
public final class ClientRelay {
    /** Maximum time to wait for the connection from Minecraft. Same as the timeout of Minecraft. */
    private static final Duration ACCEPT_TIMEOUT = Duration.ofSeconds(30);

    private ClientRelay() {}

    /**
     * Starts listening and returns the address for Minecraft to connect to. Disconnects the session
     * on failure or if no connection arrives.
     */
    public static InetSocketAddress start(Session session) throws IOException {
        ServerSocket listener = new ServerSocket();
        try {
            listener.bind(Loopback.port(0), 1);
            listener.setSoTimeout((int) ACCEPT_TIMEOUT.toMillis());
        } catch (IOException e) {
            session.finish();
            listener.close();
            throw e;
        }
        InetSocketAddress address = (InetSocketAddress) listener.getLocalSocketAddress();
        session.onClose(() -> close(listener));
        DaemonThreads.start("sug-tcp-accept", () -> acceptOne(session, listener));
        return address;
    }

    /**
     * Accepts one connection and stops listening. Does not relay on a timeout or if the session is
     * disconnected first.
     */
    private static void acceptOne(Session session, ServerSocket listener) {
        try {
            try {
                TcpRelay.start(session, listener.accept());
            } finally {
                listener.close();
            }
        } catch (IOException e) {
            session.finish();
        }
    }

    /** Stops listening and ends the waiting thread. */
    private static void close(ServerSocket listener) {
        try {
            listener.close();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
