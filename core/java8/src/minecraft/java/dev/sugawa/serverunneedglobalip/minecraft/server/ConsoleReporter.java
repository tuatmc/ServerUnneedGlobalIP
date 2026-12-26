package dev.sugawa.serverunneedglobalip.minecraft.server;

import dev.sugawa.serverunneedglobalip.core.LogText;
import dev.sugawa.serverunneedglobalip.core.SugException;
import dev.sugawa.serverunneedglobalip.core.server.SugServerListener;
import dev.sugawa.serverunneedglobalip.core.srvus.SrvUsAddresses;
import dev.sugawa.serverunneedglobalip.core.srvus.SrvUsException;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.util.List;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * Shows the status on the server console. Failures while the server is stopping are not shown. Each
 * message is one finished string, because log4j of old Minecraft versions lacks the methods with a
 * fixed number of parameters.
 */
final class ConsoleReporter implements SugServerListener {
    /** Logger. */
    private static final Logger LOGGER = LogManager.getLogger("ServerUnneedGlobalIP");

    /** Server that decides whether failures are shown and whether addresses are logged. */
    private final RunningServer minecraft;

    ConsoleReporter(RunningServer minecraft) {
        this.minecraft = minecraft;
    }

    /** Reports the listening address and the tunnel that the user must provide. */
    @Override
    public void onHttpModeStarted(InetSocketAddress listening) {
        if (!minecraft.isStopping()) {
            LOGGER.info(
                    "[ServerUnneedGlobalIP] Listening on http://"
                            + listening.getAddress().getHostAddress()
                            + ":"
                            + listening.getPort()
                            + " in HTTP mode. Publish this address as https with a tunnel such as"
                            + " Cloudflare Tunnel or ngrok, and tell players the tunnel host name"
                            + " without a port");
            LOGGER.info("[ServerUnneedGlobalIP] Ready. Players can join with the tunnel host name");
        }
    }

    /** Reports the address to give to players. */
    @Override
    public void onPublished(SrvUsAddresses addresses) {
        if (!minecraft.isStopping()) {
            LOGGER.info(
                    "[ServerUnneedGlobalIP] Server address: "
                            + LogText.of(describe(addresses.hosts())));
            LOGGER.info(
                    "[ServerUnneedGlobalIP] Ready. Players can join with the server address above");
        }
    }

    /** Reports how to check the user name and the key registration. */
    @Override
    public void onUserNameMissing(String user, String key) {
        if (!minecraft.isStopping()) {
            LOGGER.warn(
                    "[ServerUnneedGlobalIP] The address named after GITHUBLAB_USER was not"
                            + " assigned. Players can join with the server address above for now."
                            + " Check that the user name is correct and that the public key of KEY"
                            + " ("
                            + LogText.of(key)
                            + ".pub) is registered on GitHub or GitLab, then restart the server. If"
                            + " both are correct, srv.us may have been unable to verify the"
                            + " registration, so restart the server again after a while"
                            + unusableUserNameNote(user));
        }
    }

    /** Reports that players can join with the same address as before. */
    @Override
    public void onReconnected() {
        if (!minecraft.isStopping()) {
            LOGGER.info("[ServerUnneedGlobalIP] Reconnected to srv.us");
        }
    }

    /** Reports that the tunnel reconnects automatically. */
    @Override
    public void onDisconnected(SrvUsException cause) {
        if (!minecraft.isStopping()) {
            LOGGER.warn(
                    "[ServerUnneedGlobalIP] Cannot connect to srv.us. Reconnecting automatically."
                            + " If this continues, check your internet connection and that traffic to"
                            + " TCP port 22 is not blocked. Reason: "
                            + reasonOf(cause));
        }
    }

    /** Reports that the tunnel does not reconnect, and what to do. */
    @Override
    public void onHostKeyMismatch(SrvUsException cause) {
        if (!minecraft.isStopping()) {
            LOGGER.error("[ServerUnneedGlobalIP] " + reasonOf(cause));
        }
    }

    /** Reports the key that the next start will use. */
    @Override
    public void onKeySaveFailed(String key, Exception cause) {
        if (!minecraft.isStopping()) {
            LOGGER.warn(
                    "[ServerUnneedGlobalIP] Could not write "
                            + LogText.of(key)
                            + " to KEY in the config file."
                            + " Continuing as is. The next start will use the same key unless you"
                            + " change GENERATE_KEY_TYPE. Reason: "
                            + reasonOf(cause));
        }
    }

    /** Reports that the update is retried automatically. */
    @Override
    public void onServerInfoFailed(Exception cause) {
        if (!minecraft.isStopping()) {
            LOGGER.warn(
                    "[ServerUnneedGlobalIP] Could not update the server's information. Retrying"
                            + " automatically. If this continues, check your internet connection."
                            + " Reason: "
                            + reasonOf(cause));
        }
    }

    /** The peer address is included only if Minecraft also logs the IPs of players. */
    @Override
    public void onConnectFailed(InetSocketAddress client, Exception cause) {
        if (!minecraft.isStopping()) {
            LOGGER.warn(
                    "[ServerUnneedGlobalIP] A player could not connect"
                            + (minecraft.logsIps() ? " (" + LogText.of(client) + ")" : "")
                            + ". Reason: "
                            + reasonOf(cause));
        }
    }

    /** Reports that the icon is left out, and that a smaller one would be shown. */
    void reportIconOmitted() {
        if (!minecraft.isStopping()) {
            LOGGER.warn(
                    "[ServerUnneedGlobalIP] The server list information exceeds "
                            + ServerListStatus.MAX_LENGTH
                            + " characters, so"
                            + " the server icon is not shown in the server list. Make"
                            + " server-icon.png smaller (64x64, about 23 KB or less), then restart"
                            + " the server");
        }
    }

    /** Reports that nothing can be shown in the server list, but players can still join. */
    void reportStatusOmitted() {
        if (!minecraft.isStopping()) {
            LOGGER.warn(
                    "[ServerUnneedGlobalIP] The server list information exceeds "
                            + ServerListStatus.MAX_LENGTH
                            + " characters even"
                            + " without the server icon, so the MOTD, version and player count are"
                            + " not shown in the server list. Players can still join");
        }
    }

    /** Reports why the mod could not start, and what to do. */
    void reportStartFailure(Exception cause) {
        if (minecraft.isStopping()) {
            return;
        }
        logStartFailure(reasonOf(cause), StartFailureAdvice.of(cause));
        if (cause instanceof RuntimeException) {
            LOGGER.error("[ServerUnneedGlobalIP] Unexpected error", cause);
        }
    }

    /** Reports a server-ip that cannot be relayed to. */
    void reportUnsupportedServerIp() {
        logStartFailure(
                "A specific IP address is set as server-ip in server.properties",
                "Set server-ip in server.properties to empty");
    }

    /**
     * Returns a note if the user name is one that GitLab addresses are never assigned to, or an
     * empty string if it is usable.
     */
    private static String unusableUserNameNote(String user) {
        boolean unusable = user.contains(".") || user.contains("_");
        return unusable ? ". GitLab user names containing . or _ cannot be used" : "";
    }

    /** Presents the first host and puts the rest in parentheses. */
    private static String describe(List<String> hosts) {
        String others = String.join(" or ", hosts.subList(1, hosts.size()));
        return hosts.get(0)
                + (others.isEmpty() ? "" : " (players can also join with " + others + ")");
    }

    /** Puts the reason and the action into one log entry. */
    private static void logStartFailure(String reason, String advice) {
        LOGGER.error(
                "[ServerUnneedGlobalIP] This mod could not start, so players cannot join through"
                        + " it. The Minecraft server keeps running\n"
                        + "  Reason: "
                        + reason
                        + "\n  Action: "
                        + advice
                        + ". Then restart the server");
    }

    /**
     * Returns the content of the exception, safe for the log. The type name is omitted for
     * exceptions of this mod and for IOException itself, not its subclasses, because their message
     * is enough.
     */
    private static String reasonOf(Exception cause) {
        boolean messageIsEnough =
                cause instanceof SugException || cause.getClass() == IOException.class;
        return LogText.of(messageIsEnough ? cause.getMessage() : cause);
    }
}
