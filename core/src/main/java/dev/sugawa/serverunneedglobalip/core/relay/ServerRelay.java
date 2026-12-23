package dev.sugawa.serverunneedglobalip.core.relay;

import dev.sugawa.serverunneedglobalip.core.session.Session;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.Socket;

/** Relay on the server side. Connects to the port that Minecraft listens on. */
public final class ServerRelay {
    private ServerRelay() {}

    /** Connects to Minecraft and starts the relay. Disconnects the session on failure. */
    public static void start(Session session, int minecraftPort, PlayerAddresses addresses)
            throws IOException {
        Socket socket = new Socket();
        try {
            socket.bind(Loopback.port(0));
            addresses.register((InetSocketAddress) socket.getLocalSocketAddress(), session);
            socket.connect(Loopback.port(minecraftPort));
            TcpRelay.start(session, socket);
        } catch (IOException | RuntimeException e) {
            session.finish();
            socket.close();
            throw e;
        }
    }
}
