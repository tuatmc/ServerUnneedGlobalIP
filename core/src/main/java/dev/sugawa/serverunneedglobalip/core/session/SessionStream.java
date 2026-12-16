package dev.sugawa.serverunneedglobalip.core.session;

import dev.sugawa.serverunneedglobalip.core.packet.Packet;
import dev.sugawa.serverunneedglobalip.core.stream.ReliableStream;
import java.io.Closeable;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.concurrent.locks.Condition;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.Supplier;

/** HELLOとストリームをロック1つで守り, 変化を待てるようにする. ロック中に送信もTCPの読み書きもしない. */
final class SessionStream {
    /** 全メンバを守るロック. */
    private final ReentrantLock lock = new ReentrantLock();

    /** 待っているスレッドに変化を伝える. */
    private final Condition changed = lock.newCondition();

    /** 接続の確立. */
    private final HelloHandshake handshake;

    /** 確立後のストリーム. */
    private final ReliableStream stream;

    /** 中継しているTCP接続. 無ければnull. */
    private Closeable tcp;

    /** 送信を終えたか. 確立前なら取りやめたことを表す. */
    private boolean finishing;

    /** 切断が済み, 残りのパケットも送り終えたか. */
    private boolean flushed;

    SessionStream(HelloHandshake handshake, ReliableStream stream) {
        this.handshake = handshake;
        this.stream = stream;
    }

    /** ロックして実行する. */
    private <T> T locked(Supplier<T> action) {
        lock.lock();
        try {
            return action.get();
        } finally {
            lock.unlock();
        }
    }

    /** ロックして状態を変え, 待っているスレッドを起こす. */
    private void change(Runnable action) {
        locked(() -> {
            action.run();
            changed.signalAll();
            return null;
        });
    }

    /** 相手からのパケットを処理する. */
    void receive(Packet packet) {
        change(() -> {
            if (stream.finished()) {
                return;
            }
            handshake.receive(packet);
            if (handshake.isEstablished()) {
                stream.receive(packet, System.nanoTime());
            }
        });
    }

    /** 期限を過ぎた処理を行う. */
    void advance() {
        change(() -> {
            if (!finishing) {
                handshake.advance(System.nanoTime());
            }
            stream.advance(System.nanoTime());
        });
    }

    /** 次に{@link #advance}を呼ぶ時刻. */
    OptionalLong nextDeadlineNanos() {
        return locked(() ->
                handshake.isEstablished() || finishing
                        ? stream.nextDeadlineNanos()
                        : handshake.nextDeadlineNanos());
    }

    /** 送るパケットを1つ取り出す. 切断が済んでいて空なら送り終えたとみなす. */
    Optional<Packet> pollPacket() {
        return locked(() -> {
            if (handshake.pollHello()) {
                return Optional.of(new Packet.Hello());
            }
            Optional<Packet> packet = stream.pollPacket();
            if (packet.isEmpty() && stream.finished() && !flushed) {
                flushed = true;
                changed.signalAll();
            }
            return packet;
        });
    }

    /** 確立か失敗まで待つ. */
    void awaitEstablished() throws HelloTimeoutException, IOException {
        locked(() -> {
            while (handshake.isWaiting() && !finishing) {
                changed.awaitUninterruptibly();
            }
            return null;
        });
        if (locked(handshake::isExpired)) {
            throw new HelloTimeoutException("No HELLO arrived from the peer");
        }
        if (!locked(handshake::isEstablished)) {
            throw new IOException("Connection establishment was canceled");
        }
    }

    /** 上限を下回るのを待ってデータを送る. 送信を終えた後は捨てる. */
    void write(ByteBuffer data) {
        locked(() -> {
            while (stream.unackedBytes() >= ReliableStream.MAX_BUFFERED_BYTES && !isEnded()) {
                changed.awaitUninterruptibly();
            }
            stream.write(data, System.nanoTime());
            return null;
        });
    }

    /** 受信したデータを待って取り出す. 切断が済んで残りも無ければ空. */
    Optional<ByteBuffer> read() {
        return locked(() -> {
            Optional<ByteBuffer> data = stream.pollData();
            while (data.isEmpty() && !flushed) {
                changed.awaitUninterruptibly();
                data = stream.pollData();
            }
            return data;
        });
    }

    /** 送信を終える. */
    void finish() {
        change(this::finishLocked);
    }

    /** ロックした状態で送信を終える. */
    private void finishLocked() {
        finishing = true;
        stream.finish(System.nanoTime());
    }

    /** TCP接続が無ければ送信を終える. あればfalseを返し, 何もしない. */
    boolean finishUnlessAttached() {
        return locked(() -> {
            if (tcp != null) {
                return false;
            }
            finishLocked();
            changed.signalAll();
            return true;
        });
    }

    /** TCP接続を結びつける. 先に相手が切断していても, 届いたデータを渡せるように受け付ける. 送信を終えていればfalse. */
    boolean attach(Closeable connection) {
        return locked(() -> {
            if (finishing) {
                return false;
            }
            tcp = connection;
            return true;
        });
    }

    /** 結びつけたTCP接続. */
    Optional<Closeable> attached() {
        return locked(() -> Optional.ofNullable(tcp));
    }

    /** 中継するTCP接続が無いまま切断が済み, 以後も{@link #attach}されないか. */
    boolean isAbandoned() {
        return locked(() -> flushed && finishing && tcp == null);
    }

    /** これ以上送れないか. */
    private boolean isEnded() {
        return finishing || stream.finished();
    }

    /** 相手のFINから上限までに届かなかったバイト数. */
    int missingBytes() {
        return locked(stream::missingBytes);
    }

    /** ACKが進まず打ち切ったか. */
    boolean stalled() {
        return locked(stream::stalled);
    }
}
