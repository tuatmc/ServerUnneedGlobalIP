package dev.sugawa.serverunneedglobalip.core.relay;

import dev.sugawa.serverunneedglobalip.core.session.Session;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.Socket;

/** サーバ側の中継. Minecraftが待ち受けているポートに接続する. */
public final class ServerRelay {
    private ServerRelay() {}

    /** Minecraftに接続して中継を始める. 失敗したらセッションを切断する. */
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
