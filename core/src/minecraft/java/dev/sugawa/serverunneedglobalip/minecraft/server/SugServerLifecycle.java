package dev.sugawa.serverunneedglobalip.minecraft.server;

import dev.sugawa.serverunneedglobalip.core.SugException;
import dev.sugawa.serverunneedglobalip.core.config.ConfigProvider;
import dev.sugawa.serverunneedglobalip.core.server.SugServer;
import dev.sugawa.serverunneedglobalip.core.signaling.GameVersion;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.file.Path;
import net.minecraft.SharedConstants;
import net.minecraft.server.MinecraftServer;

/** 専用サーバの開始と終了に合わせて{@link SugServer}を動かす. メソッドはMinecraftのサーバのスレッドから呼ぶ. */
public final class SugServerLifecycle {
    /** 中継で接続する先のアドレス. */
    private static final String RELAY_DESTINATION = "127.0.0.1";

    /** 設定の読み込み. */
    private final ConfigLoader configLoader;

    /** Minecraftのゲームディレクトリ. */
    private final Path gameDirectory;

    /** 動かしているサーバ. 用意できなければnull. */
    private SugServer sugServer;

    public SugServerLifecycle(ConfigLoader configLoader, Path gameDirectory) {
        this.configLoader = configLoader;
        this.gameDirectory = gameDirectory;
    }

    /** Minecraftが待ち受けを始めた後に呼ぶ. 時間のかかる処理は別のスレッドで行い, 失敗はログに出す. */
    public void start(MinecraftServer minecraft) {
        ConsoleReporter console = new ConsoleReporter(minecraft);
        try {
            InetSocketAddress listening = ((TcpListener) minecraft.getConnection()).sugTcpAddress();
            if (!acceptsRelay(listening.getAddress())) {
                console.reportUnsupportedServerIp();
                return;
            }
            sugServer = create(minecraft, listening.getPort(), console);
            ActualAddresses.use(sugServer.playerAddresses());
            startInBackground(sugServer, console);
        } catch (SugException | RuntimeException e) {
            console.reportStartFailure(e);
        }
    }

    /** Minecraftの停止が始まったときに呼ぶ. 新しい参加だけを断る. 始まっていなければ何もしない. */
    public void stopAccepting() {
        if (sugServer != null) {
            sugServer.stopAccepting();
        }
    }

    /** Minecraftがプレイヤーを切断した後に呼ぶ. 切断の理由などを送り終えるまで待つ. 始まっていなければ何もしない. */
    public void stop() {
        if (sugServer != null) {
            sugServer.close();
        }
    }

    /** 中継の接続を受け付けるアドレスで待ち受けているか. */
    private static boolean acceptsRelay(InetAddress listening) {
        return listening.isAnyLocalAddress()
                || listening.getHostAddress().equals(RELAY_DESTINATION);
    }

    /** 設定を読んで用意する. */
    private SugServer create(MinecraftServer minecraft, int port, ConsoleReporter console)
            throws SugException {
        ConfigProvider config = configLoader.load();
        return new SugServer(
                config,
                gameDirectory,
                port,
                minecraft::getMotd,
                new GameVersion(minecraft.getServerVersion(), SharedConstants.getProtocolVersion()),
                console);
    }

    /** NATチェックと鍵の作成を待たずに戻る. */
    private static void startInBackground(SugServer server, ConsoleReporter console) {
        Thread.ofPlatform().name("sug-start").daemon().start(() -> open(server, console));
    }

    /** 始めて, 失敗すれば知らせる. */
    private static void open(SugServer server, ConsoleReporter console) {
        try {
            server.start();
        } catch (SugException | IOException | RuntimeException e) {
            console.reportStartFailure(e);
        }
    }
}
