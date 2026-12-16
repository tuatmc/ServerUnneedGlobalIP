package dev.sugawa.serverunneedglobalip.core.relay;

import dev.sugawa.serverunneedglobalip.core.session.Session;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.Socket;
import java.nio.ByteBuffer;
import java.time.Duration;
import java.util.Arrays;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** 1つのTCP接続とセッションの間を, 読みと書きの2つのスレッドで中継する. */
final class TcpRelay {
    /** ロガー. */
    private static final Logger LOGGER = LoggerFactory.getLogger(TcpRelay.class);

    /** TCPから1回に読む最大のバイト数. */
    private static final int READ_SIZE = 64 * 1024;

    /** 書き終えてから, Minecraftが閉じるのを待つ上限. */
    private static final Duration LINGER = Duration.ofSeconds(1);

    /** 中継するセッション. */
    private final Session session;

    /** Minecraftとの接続. */
    private final Socket socket;

    private TcpRelay(Session session, Socket socket) {
        this.session = session;
        this.socket = socket;
    }

    /** 中継を始める. 既にセッションが切れていれば, 接続を閉じて失敗する. */
    static void start(Session session, Socket socket) throws IOException {
        if (!session.attach(socket)) {
            socket.close();
            throw new IOException("The session is already disconnected");
        }
        TcpRelay relay = new TcpRelay(session, socket);
        Thread reader =
                Thread.ofPlatform().name("sug-tcp-read").daemon().start(relay::readUntilClosed);
        Thread.ofPlatform()
                .name("sug-tcp-write")
                .daemon()
                .start(() -> relay.writeUntilClosed(reader));
    }

    /** TCPが閉じるまで読んで送る. 異常な切断もEOFと同じに扱う. */
    private void readUntilClosed() {
        try {
            InputStream in = socket.getInputStream();
            byte[] buffer = new byte[READ_SIZE];
            for (int size = in.read(buffer); size >= 0; size = in.read(buffer)) {
                session.write(ByteBuffer.wrap(Arrays.copyOf(buffer, size)));
            }
        } catch (IOException e) {
            LOGGER.debug("Stopped reading from TCP: {}", session.peer(), e);
        } finally {
            session.finish();
        }
    }

    /** セッションが切れるまで受信したデータを書き, TCPを閉じてセッションを破棄する. */
    private void writeUntilClosed(Thread reader) {
        try (socket) {
            socket.setTcpNoDelay(true);
            writeAll(socket.getOutputStream());
            socket.shutdownOutput();
            reader.join(LINGER);
        } catch (IOException e) {
            LOGGER.debug("Stopped writing to TCP: {}", session.peer(), e);
            discardUntilClosed();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } finally {
            session.release();
        }
    }

    /** 受信したデータを残らず書く. */
    private void writeAll(OutputStream out) throws IOException {
        Optional<ByteBuffer> received = session.read();
        while (received.isPresent()) {
            ByteBuffer data = received.get();
            out.write(data.array(), data.arrayOffset() + data.position(), data.remaining());
            received = session.read();
        }
    }

    /** 書けなくなったので送信を終え, セッションが切れるまで受信したデータを捨てる. */
    private void discardUntilClosed() {
        session.finish();
        boolean received;
        do {
            received = session.read().isPresent();
        } while (received);
    }
}
