package dev.sugawa.serverunneedglobalip.minecraft.server;

import dev.sugawa.serverunneedglobalip.core.SugException;
import dev.sugawa.serverunneedglobalip.core.server.SugServerListener;
import java.io.IOException;
import java.net.InetSocketAddress;
import net.minecraft.server.MinecraftServer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** サーバのコンソールに状態を表示する. 停止中の失敗は表示しない. */
final class ConsoleReporter implements SugServerListener {
    /** ロガー. */
    private static final Logger LOGGER = LoggerFactory.getLogger("ServerUnneedGlobalIP");

    /** 失敗を表示するかと, アドレスをログに出すかを決めるサーバ. */
    private final MinecraftServer minecraft;

    /** HTTPモードで始めたか. */
    private volatile boolean httpMode;

    ConsoleReporter(MinecraftServer minecraft) {
        this.minecraft = minecraft;
    }

    /** プレイヤーに伝えるアドレスを表示する. */
    @Override
    public void onAddressDecided(String address) {
        if (!isStopping()) {
            LOGGER.info("[ServerUnneedGlobalIP] サーバアドレス: {}", address);
        }
    }

    /** 次の起動でアドレスが変わることを知らせる. */
    @Override
    public void onTopicSaveFailed(Exception cause) {
        if (!isStopping()) {
            LOGGER.warn(
                    "[ServerUnneedGlobalIP] 作ったTOPICを設定ファイルに書けませんでした."
                            + " このまま続けますが, 次の起動でサーバアドレスが変わります. 理由: {}",
                    reasonOf(cause));
        }
    }

    /** 待ち受けているアドレスと, 利用者が用意するトンネルを知らせる. */
    @Override
    public void onHttpModeStarted(InetSocketAddress listening) {
        httpMode = true;
        if (!isStopping()) {
            LOGGER.info(
                    "[ServerUnneedGlobalIP] HTTPモードで http://{}:{} を待ち受けています."
                            + " Cloudflare Tunnelやngrokなどでこのアドレスをhttpsとして公開し,"
                            + " 公開したホスト名 (ポートは付けない) をプレイヤーに伝えてください",
                    listening.getAddress().getHostAddress(),
                    listening.getPort());
        }
    }

    /** 自動でやり直すことを知らせる. */
    @Override
    public void onServerInfoFailed(Exception cause) {
        if (!isStopping()) {
            LOGGER.warn(
                    "[ServerUnneedGlobalIP] サーバの情報を更新できませんでした. 自動でやり直します."
                            + " 続くときはインターネット接続を確かめてください. 理由: {}",
                    reasonOf(cause));
        }
    }

    /** 相手のアドレスは, server.propertiesのlog-ipsがtrueのときだけ付ける. */
    @Override
    public void onConnectFailed(InetSocketAddress client, Exception cause) {
        if (!isStopping()) {
            LOGGER.warn(
                    "[ServerUnneedGlobalIP] プレイヤーが接続できませんでした{}. 理由: {}",
                    minecraft.logIPs() ? " (" + client + ")" : "",
                    reasonOf(cause));
        }
    }

    /** プレイヤーが参加できるようになったことを知らせる. */
    void reportStarted() {
        if (!isStopping()) {
            LOGGER.info(
                    "[ServerUnneedGlobalIP] 準備ができました. プレイヤーは{}で参加できます",
                    httpMode ? "トンネルのホスト名" : "上のサーバアドレス");
        }
    }

    /** 始められなかった理由と対処を知らせる. */
    void reportStartFailure(Exception cause) {
        if (isStopping()) {
            return;
        }
        logStartFailure(reasonOf(cause), StartFailureAdvice.of(cause));
        if (cause instanceof RuntimeException) {
            LOGGER.error("[ServerUnneedGlobalIP] 想定外のエラー", cause);
        }
    }

    /** 中継できないserver-ipを知らせる. */
    void reportUnsupportedServerIp() {
        logStartFailure("server.propertiesのserver-ipに特定のIPアドレスが設定されています", "server-ipを空にしてください");
    }

    /** 理由と対処を1つのログにまとめる. */
    private static void logStartFailure(String reason, String advice) {
        LOGGER.error(
                "[ServerUnneedGlobalIP] 開始できなかったため, プレイヤーはこのModを通して参加できません."
                        + " Minecraftのサーバはこのまま動きます\n  理由: {}\n  対処: {}. その後, サーバを起動し直してください",
                reason,
                advice);
    }

    /** 例外の内容を返す. Modの例外と, 子の型ではないIOExceptionは文だけで分かるので, 型名を付けない. */
    private static String reasonOf(Exception cause) {
        boolean messageIsEnough =
                cause instanceof SugException || cause.getClass() == IOException.class;
        return messageIsEnough ? cause.getMessage() : cause.toString();
    }

    /** 終了の途中か. クラッシュでは{@link MinecraftServer#isRunning}がtrueのままになる. */
    private boolean isStopping() {
        return !minecraft.isRunning() || minecraft.isStopped();
    }
}
