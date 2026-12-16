package dev.sugawa.serverunneedglobalip.minecraft.server;

import dev.sugawa.serverunneedglobalip.core.SugException;
import dev.sugawa.serverunneedglobalip.core.server.SugServerListener;
import dev.sugawa.serverunneedglobalip.core.srvus.SrvUsAddresses;
import dev.sugawa.serverunneedglobalip.core.srvus.SrvUsException;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.util.List;
import net.minecraft.server.MinecraftServer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** サーバのコンソールに状態を表示する. 停止中の失敗は表示しない. */
final class ConsoleReporter implements SugServerListener {
    /** ロガー. */
    private static final Logger LOGGER = LoggerFactory.getLogger("ServerUnneedGlobalIP");

    /** 失敗を表示するかと, アドレスをログに出すかを決めるサーバ. */
    private final MinecraftServer minecraft;

    ConsoleReporter(MinecraftServer minecraft) {
        this.minecraft = minecraft;
    }

    /** 待ち受けているアドレスと, 利用者が用意するトンネルを知らせる. */
    @Override
    public void onHttpModeStarted(InetSocketAddress listening) {
        if (!isStopping()) {
            LOGGER.info(
                    "[ServerUnneedGlobalIP] HTTPモードで http://{}:{} を待ち受けています."
                            + " Cloudflare Tunnelやngrokなどでこのアドレスをhttpsとして公開し,"
                            + " 公開したホスト名 (ポートは付けない) をプレイヤーに伝えてください",
                    listening.getAddress().getHostAddress(),
                    listening.getPort());
            LOGGER.info("[ServerUnneedGlobalIP] 準備ができました. プレイヤーはトンネルのホスト名で参加できます");
        }
    }

    /** プレイヤーに伝えるアドレスを知らせる. */
    @Override
    public void onPublished(SrvUsAddresses addresses) {
        if (!isStopping()) {
            LOGGER.info("[ServerUnneedGlobalIP] サーバアドレス: {}", describe(addresses.hosts()));
            LOGGER.info("[ServerUnneedGlobalIP] 準備ができました. プレイヤーは上のサーバアドレスで参加できます");
        }
    }

    /** ユーザー名の誤りと鍵の登録の確かめ方を知らせる. */
    @Override
    public void onUserNameMissing(String user, String key) {
        if (!isStopping()) {
            LOGGER.warn(
                    "[ServerUnneedGlobalIP] GITHUBLAB_USERの名前のアドレスは付きませんでした."
                            + " 今は上のアドレスで参加できます. ユーザー名が正しいかと, KEYの公開鍵 ({}.pub) を"
                            + "GitHubかGitLabに登録したかを確かめて, サーバを起動し直してください."
                            + " 正しければ, srv.usが登録を確かめられなかった可能性があるので, 時間をおいて起動し直してください{}",
                    key,
                    unusableUserNameNote(user));
        }
    }

    /** 前と同じアドレスで参加できることを知らせる. */
    @Override
    public void onReconnected() {
        if (!isStopping()) {
            LOGGER.info("[ServerUnneedGlobalIP] srv.usにつなぎ直しました");
        }
    }

    /** 自動でつなぎ直すことを知らせる. */
    @Override
    public void onDisconnected(SrvUsException cause) {
        if (!isStopping()) {
            LOGGER.warn(
                    "[ServerUnneedGlobalIP] srv.usにつながりません. 自動でつなぎ直します."
                            + " 続くときは, インターネット接続と,"
                            + " TCPの22番ポートへの通信が止められていないかを確かめてください. 理由: {}",
                    reasonOf(cause));
        }
    }

    /** つなぎ直さないことと, 対処を知らせる. */
    @Override
    public void onHostKeyMismatch(SrvUsException cause) {
        if (!isStopping()) {
            LOGGER.error("[ServerUnneedGlobalIP] {}", reasonOf(cause));
        }
    }

    /** 次の起動で使う鍵を知らせる. */
    @Override
    public void onKeySaveFailed(String key, Exception cause) {
        if (!isStopping()) {
            LOGGER.warn(
                    "[ServerUnneedGlobalIP] 設定ファイルのKEYに {} を書けませんでした. このまま続けます."
                            + " GENERATE_KEY_TYPEを変えなければ, 次の起動でも同じ鍵を使います. 理由: {}",
                    key,
                    reasonOf(cause));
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

    /** アドレスが付くことのないGitLabのユーザー名なら, そのことを書いた文. 使える名前なら空. */
    private static String unusableUserNameNote(String user) {
        boolean unusable = user.contains(".") || user.contains("_");
        return unusable ? ". GitLabのユーザー名に . か _ があると使えません" : "";
    }

    /** 1つ目を案内し, 残りは括弧に入れる. */
    private static String describe(List<String> hosts) {
        String others = String.join(", ", hosts.subList(1, hosts.size()));
        return hosts.getFirst() + (others.isEmpty() ? "" : " (" + others + " でも参加できます)");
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
