package dev.sugawa.serverunneedglobalip.minecraft.client;

import dev.sugawa.serverunneedglobalip.core.SugException;
import dev.sugawa.serverunneedglobalip.core.client.TargetServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.util.concurrent.Executor;
import java.util.function.Consumer;
import net.minecraft.network.chat.Component;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** このModで接続するサーバへの1回の接続. 中断した後は, 結果が出ても接続もエラーの表示もしない. */
public final class SugConnector {
    /** ロガー. */
    private static final Logger LOGGER = LoggerFactory.getLogger(SugConnector.class);

    /** 接続するサーバ. */
    private final TargetServer server;

    /** 描画スレッド. */
    private final Executor renderThread;

    /** 接続先が決まったときに, 接続のスレッドで呼ぶ処理. */
    private final Consumer<InetSocketAddress> onConnected;

    /** 失敗したときに, 描画スレッドで呼ぶ処理. */
    private final Consumer<Component> onFailed;

    /** 接続のスレッド. */
    private final Thread thread;

    /** 中断したか. */
    private boolean cancelled;

    /**
     * 接続の準備をする.
     *
     * @param server 接続するサーバ
     * @param renderThread 描画スレッド
     * @param onNatChecked NATチェックに成功したときに, 接続のスレッドで呼ぶ処理
     * @param onConnected Minecraftの接続先が決まったときに, 接続のスレッドで呼ぶ処理
     * @param onFailed 失敗したときに, 理由を渡して描画スレッドで呼ぶ処理
     */
    public SugConnector(
            TargetServer server,
            Executor renderThread,
            Runnable onNatChecked,
            Consumer<InetSocketAddress> onConnected,
            Consumer<Component> onFailed) {
        this.server = server;
        this.renderThread = renderThread;
        this.onConnected = onConnected;
        this.onFailed = onFailed;
        thread =
                Thread.ofPlatform()
                        .name("sug-connector")
                        .daemon()
                        .unstarted(() -> connect(onNatChecked));
    }

    /** 接続を始める. */
    public void start() {
        thread.start();
    }

    /** 接続を中断する. 結果が出た後は何もしない. */
    public void cancel() {
        synchronized (this) {
            cancelled = true;
        }
        thread.interrupt();
    }

    /** 結果が出るまで待ち, 知らせる. */
    private void connect(Runnable onNatChecked) {
        try {
            InetSocketAddress destination = SugClientHolder.get().connect(server, onNatChecked);
            if (!runUnlessCancelled(() -> onConnected.accept(destination))) {
                discard(destination);
            }
        } catch (SugException | IOException | RuntimeException e) {
            fail(e);
        }
    }

    /** 失敗を知らせる. */
    private void fail(Exception cause) {
        if (runUnlessCancelled(() -> ConnectionFailure.log(server.host(), cause))) {
            Component reason = ConnectionFailure.describe(cause);
            renderThread.execute(() -> runUnlessCancelled(() -> onFailed.accept(reason)));
        }
    }

    /** 中断していなければ, {@link #cancel}と重ならないように呼ぶ. 呼んだときだけtrue. */
    private synchronized boolean runUnlessCancelled(Runnable action) {
        if (!cancelled) {
            action.run();
            return true;
        }
        return false;
    }

    /** 使わなくなった中継に接続してすぐ切り, 待ち受けの時間切れを待たずに閉じさせる. */
    private static void discard(InetSocketAddress destination) {
        if (!destination.getAddress().isLoopbackAddress()) {
            return;
        }
        try {
            new Socket(destination.getAddress(), destination.getPort()).close();
        } catch (IOException e) {
            LOGGER.debug("The relay is already closed", e);
        }
    }
}
