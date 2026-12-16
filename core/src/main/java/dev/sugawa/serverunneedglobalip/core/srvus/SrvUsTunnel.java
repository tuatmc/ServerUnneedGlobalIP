package dev.sugawa.serverunneedglobalip.core.srvus;

import java.io.Closeable;
import java.nio.file.Path;
import java.time.Duration;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

/** HTTPの待ち受けをsrv.usで公開し続ける. 切れたらつなぎ直す. 1つにつき1回だけ始められる. */
public final class SrvUsTunnel implements Closeable {
    /** 接続を作る. */
    private final Supplier<? extends SrvUsConnection> connector;

    /** つなぎ直すまでの待ち時間. */
    private final ReconnectPolicy policy;

    /** 通知先. */
    private final SrvUsListener listener;

    /** 接続と再接続を行うスレッド. */
    private final Thread thread =
            Thread.ofPlatform().name("sug-srvus").daemon().unstarted(this::run);

    /** 閉じたら0になる. */
    private final CountDownLatch closed = new CountDownLatch(1);

    /** 今の接続. 始める前はnull. */
    private SrvUsConnection current;

    /** 最後に知らせたアドレス. 一度もつながっていなければnull. */
    private SrvUsAddresses published;

    /** つながらないことを知らせた後か. */
    private boolean disconnectionReported;

    SrvUsTunnel(
            Supplier<? extends SrvUsConnection> connector,
            ReconnectPolicy policy,
            SrvUsListener listener) {
        this.connector = connector;
        this.policy = policy;
        this.listener = listener;
    }

    /**
     * 鍵を読み, ホスト鍵のファイルを用意する. まだつながない.
     *
     * @param gameDirectory Minecraftのゲームディレクトリ
     * @param key 接続に使う鍵
     * @param user 設定のGITHUBLAB_USER. 空でもよい
     * @param httpPort 公開する{@code 127.0.0.1}のHTTPのポート
     * @param listener 通知先
     * @return 始める前のトンネル
     * @throws SrvUsException ホスト鍵のファイルを使えないとき. 文に対処を含む
     */
    public static SrvUsTunnel create(
            Path gameDirectory, SshKey key, String user, int httpPort, SrvUsListener listener)
            throws SrvUsException {
        Path knownHosts =
                gameDirectory
                        .toAbsolutePath()
                        .resolve(SshKeyStore.DEFAULT_DIRECTORY + "known_hosts")
                        .normalize();
        return new SrvUsTunnel(
                SshConnector.create(knownHosts, key, user, httpPort),
                ReconnectPolicy.DEFAULT,
                listener);
    }

    /** 別のスレッドでつなぎ始める. つながるのを待たない. */
    public void start() {
        thread.start();
    }

    /** 切って, つなぎ直すのをやめる. ブロックしない. */
    @Override
    public synchronized void close() {
        closed.countDown();
        if (current != null) {
            current.close();
        }
    }

    /** 閉じられるか, ホスト鍵が合わなくなるまで, つなぎ続ける. */
    private void run() {
        Duration delay = Duration.ZERO;
        try {
            do {
                delay = policy.nextDelay(delay, connectOnce());
            } while (!awaitClosed(delay));
        } catch (HostKeyMismatchException e) {
            if (!isClosed()) {
                listener.onHostKeyMismatch(e);
            }
        }
    }

    /** 1回つなぎ, 切れるまで待つ. 公開していた時間を返す. */
    private Duration connectOnce() throws HostKeyMismatchException {
        try (SrvUsConnection connection = connector.get()) {
            if (!use(connection)) {
                return Duration.ZERO;
            }
            SrvUsAddresses addresses = connection.open();
            long openedAt = System.nanoTime();
            reportConnected(addresses);
            connection.awaitDisconnected();
            reportDisconnected(new SrvUsException("The connection was lost"));
            return Duration.ofNanos(System.nanoTime() - openedAt);
        } catch (HostKeyMismatchException e) {
            throw e;
        } catch (SrvUsException e) {
            reportDisconnected(e);
            return Duration.ZERO;
        }
    }

    /** {@link #close}で切れるようにする. 既に閉じていればfalse. */
    private synchronized boolean use(SrvUsConnection connection) {
        current = connection;
        return !isClosed();
    }

    /** つながったことを, 停止中でなければ知らせる. */
    private void reportConnected(SrvUsAddresses addresses) {
        disconnectionReported = false;
        if (isClosed()) {
            return;
        }
        if (addresses.equals(published)) {
            listener.onReconnected();
        } else {
            published = addresses;
            listener.onPublished(addresses);
        }
    }

    /** つながらないことを, 停止中でなければ最初の1回だけ知らせる. */
    private void reportDisconnected(SrvUsException cause) {
        if (!disconnectionReported && !isClosed()) {
            disconnectionReported = true;
            listener.onDisconnected(cause);
        }
    }

    /** 閉じたか. */
    private boolean isClosed() {
        return closed.getCount() == 0;
    }

    /** 閉じられるか時間が過ぎるまで待つ. 閉じたならtrue. 停止にinterruptは使わず, jschが遅れて送ることがあるので, 無視して待ち直す. */
    private boolean awaitClosed(Duration delay) {
        long deadline = System.nanoTime() + delay.toNanos();
        while (true) {
            try {
                return closed.await(deadline - System.nanoTime(), TimeUnit.NANOSECONDS);
            } catch (InterruptedException e) {
                // 待ち直す
            }
        }
    }
}
