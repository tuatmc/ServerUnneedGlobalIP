package dev.sugawa.serverunneedglobalip.core.relay;

import dev.sugawa.serverunneedglobalip.core.session.Session;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.time.Duration;

/** クライアント側の中継. Minecraftからの接続を1つだけ受ける. */
public final class ClientRelay {
    /** Minecraftの接続を待つ上限. Minecraftのタイムアウトと同じ. */
    private static final Duration ACCEPT_TIMEOUT = Duration.ofSeconds(30);

    private ClientRelay() {}

    /** 待ち受けを始め, Minecraftの接続先を返す. 失敗するか接続が来なければセッションを切断する. */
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
        Thread.ofPlatform()
                .name("sug-tcp-accept")
                .daemon()
                .start(() -> acceptOne(session, listener));
        return address;
    }

    /** 1つ受けて待ち受けを閉じる. 時間切れや, 先にセッションが切れたときは中継しない. */
    private static void acceptOne(Session session, ServerSocket listener) {
        try (listener) {
            TcpRelay.start(session, listener.accept());
        } catch (IOException e) {
            session.finish();
        }
    }

    /** 待ち受けを閉じ, 待っているスレッドを終わらせる. */
    private static void close(ServerSocket listener) {
        try {
            listener.close();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
