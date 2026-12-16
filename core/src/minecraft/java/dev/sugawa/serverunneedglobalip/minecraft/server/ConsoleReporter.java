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
                    "[ServerUnneedGlobalIP] Listening on http://{}:{} in HTTP mode. Publish this"
                            + " address as https with a tunnel such as Cloudflare Tunnel or ngrok,"
                            + " and tell players the tunnel host name without a port",
                    listening.getAddress().getHostAddress(),
                    listening.getPort());
            LOGGER.info("[ServerUnneedGlobalIP] Ready. Players can join with the tunnel host name");
        }
    }

    /** プレイヤーに伝えるアドレスを知らせる. */
    @Override
    public void onPublished(SrvUsAddresses addresses) {
        if (!isStopping()) {
            LOGGER.info("[ServerUnneedGlobalIP] Server address: {}", describe(addresses.hosts()));
            LOGGER.info(
                    "[ServerUnneedGlobalIP] Ready. Players can join with the server address above");
        }
    }

    /** ユーザー名の誤りと鍵の登録の確かめ方を知らせる. */
    @Override
    public void onUserNameMissing(String user, String key) {
        if (!isStopping()) {
            LOGGER.warn(
                    "[ServerUnneedGlobalIP] The address named after GITHUBLAB_USER was not"
                            + " assigned. Players can join with the server address above for now."
                            + " Check that the user name is correct and that the public key of KEY"
                            + " ({}.pub) is registered on GitHub or GitLab, then restart the"
                            + " server. If both are correct, srv.us may have been unable to verify"
                            + " the registration, so restart the server again after a while{}",
                    key,
                    unusableUserNameNote(user));
        }
    }

    /** 前と同じアドレスで参加できることを知らせる. */
    @Override
    public void onReconnected() {
        if (!isStopping()) {
            LOGGER.info("[ServerUnneedGlobalIP] Reconnected to srv.us");
        }
    }

    /** 自動でつなぎ直すことを知らせる. */
    @Override
    public void onDisconnected(SrvUsException cause) {
        if (!isStopping()) {
            LOGGER.warn(
                    "[ServerUnneedGlobalIP] Cannot connect to srv.us. Reconnecting automatically."
                            + " If this continues, check your internet connection and that traffic to"
                            + " TCP port 22 is not blocked. Reason: {}",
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
                    "[ServerUnneedGlobalIP] Could not write {} to KEY in the config file."
                            + " Continuing as is. The next start will use the same key unless you"
                            + " change GENERATE_KEY_TYPE. Reason: {}",
                    key,
                    reasonOf(cause));
        }
    }

    /** 自動でやり直すことを知らせる. */
    @Override
    public void onServerInfoFailed(Exception cause) {
        if (!isStopping()) {
            LOGGER.warn(
                    "[ServerUnneedGlobalIP] Could not update the server's information. Retrying"
                            + " automatically. If this continues, check your internet connection."
                            + " Reason: {}",
                    reasonOf(cause));
        }
    }

    /** 相手のアドレスは, server.propertiesのlog-ipsがtrueのときだけ付ける. */
    @Override
    public void onConnectFailed(InetSocketAddress client, Exception cause) {
        if (!isStopping()) {
            LOGGER.warn(
                    "[ServerUnneedGlobalIP] A player could not connect{}. Reason: {}",
                    minecraft.logIPs() ? " (" + client + ")" : "",
                    reasonOf(cause));
        }
    }

    /** アイコンを除いて送ることと, 小さくすれば出ることを知らせる. */
    void reportIconOmitted() {
        if (!isStopping()) {
            LOGGER.warn(
                    "[ServerUnneedGlobalIP] The server list information exceeds {} characters, so"
                            + " the server icon is not shown in the server list. Make"
                            + " server-icon.png smaller (64x64, about 23 KB or less), then restart"
                            + " the server",
                    ServerListStatus.MAX_LENGTH);
        }
    }

    /** 一覧に何も出せないが, 参加はできることを知らせる. */
    void reportStatusOmitted() {
        if (!isStopping()) {
            LOGGER.warn(
                    "[ServerUnneedGlobalIP] The server list information exceeds {} characters even"
                            + " without the server icon, so the MOTD, version and player count are"
                            + " not shown in the server list. Players can still join",
                    ServerListStatus.MAX_LENGTH);
        }
    }

    /** 始められなかった理由と対処を知らせる. */
    void reportStartFailure(Exception cause) {
        if (isStopping()) {
            return;
        }
        logStartFailure(reasonOf(cause), StartFailureAdvice.of(cause));
        if (cause instanceof RuntimeException) {
            LOGGER.error("[ServerUnneedGlobalIP] Unexpected error", cause);
        }
    }

    /** 中継できないserver-ipを知らせる. */
    void reportUnsupportedServerIp() {
        logStartFailure(
                "A specific IP address is set as server-ip in server.properties",
                "Set server-ip in server.properties to empty");
    }

    /** アドレスが付くことのないGitLabのユーザー名なら, そのことを書いた文. 使える名前なら空. */
    private static String unusableUserNameNote(String user) {
        boolean unusable = user.contains(".") || user.contains("_");
        return unusable ? ". GitLab user names containing . or _ cannot be used" : "";
    }

    /** 1つ目を案内し, 残りは括弧に入れる. */
    private static String describe(List<String> hosts) {
        String others = String.join(" or ", hosts.subList(1, hosts.size()));
        return hosts.getFirst()
                + (others.isEmpty() ? "" : " (players can also join with " + others + ")");
    }

    /** 理由と対処を1つのログにまとめる. */
    private static void logStartFailure(String reason, String advice) {
        LOGGER.error(
                "[ServerUnneedGlobalIP] This mod could not start, so players cannot join through"
                        + " it. The Minecraft server keeps running\n"
                        + "  Reason: {}\n"
                        + "  Action: {}. Then restart the server",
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
