package dev.sugawa.serverunneedglobalip.minecraft.server;

import dev.sugawa.serverunneedglobalip.core.SugException;
import dev.sugawa.serverunneedglobalip.core.config.ConfigProvider;
import dev.sugawa.serverunneedglobalip.core.config.ConfigType;
import dev.sugawa.serverunneedglobalip.core.server.SugServer;
import dev.sugawa.serverunneedglobalip.minecraft.config.TomlConfigProvider;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.file.Path;

/**
 * Runs {@link SugServer} along with the start and stop of the dedicated server. Call the methods
 * from the Minecraft server thread.
 */
public final class SugServerLifecycle {
    /** Address that the relay connects to. */
    private static final String RELAY_DESTINATION = "127.0.0.1";

    /** Directory of the config files. */
    private final Path configDirectory;

    /** Game directory of Minecraft. */
    private final Path gameDirectory;

    /** Running server. Null if it could not be prepared. */
    private SugServer sugServer;

    public SugServerLifecycle(Path configDirectory, Path gameDirectory) {
        this.configDirectory = configDirectory;
        this.gameDirectory = gameDirectory;
    }

    /**
     * Call after Minecraft starts listening. Slow work runs on another thread, and failures are
     * logged.
     */
    public void start(RunningServer minecraft) {
        ConsoleReporter console = new ConsoleReporter(minecraft);
        try {
            InetSocketAddress listening = minecraft.tcpAddress();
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

    /**
     * Call when Minecraft begins to stop. Refuses only new players. Does nothing if not started.
     */
    public void stopAccepting() {
        if (sugServer != null) {
            sugServer.stopAccepting();
        }
    }

    /**
     * Call after Minecraft disconnects the players. Waits until remaining data such as the
     * disconnect reason is sent. Does nothing if not started.
     */
    public void stop() {
        if (sugServer != null) {
            sugServer.close();
        }
    }

    /** Returns whether the server listens on an address that accepts relay connections. */
    private static boolean acceptsRelay(InetAddress listening) {
        return listening.isAnyLocalAddress()
                || listening.getHostAddress().equals(RELAY_DESTINATION);
    }

    /**
     * Reads the config and prepares the server. Accepts every connection ID, because Minecraft
     * before 26.4 has none.
     */
    private SugServer create(RunningServer minecraft, int port, ConsoleReporter console)
            throws SugException {
        ConfigProvider config =
                TomlConfigProvider.load(configDirectory, ConfigType.COMMON, ConfigType.SERVER);
        return new SugServer(
                config,
                gameDirectory,
                port,
                new ServerListStatus(minecraft, console)::read,
                connectionId -> true,
                console);
    }

    /** Returns without waiting for the NAT check and the key creation. */
    private static void startInBackground(SugServer server, ConsoleReporter console) {
        Thread thread = new Thread(() -> open(server, console), "sug-start");
        thread.setDaemon(true);
        thread.start();
    }

    /** Starts the server and reports a failure. */
    private static void open(SugServer server, ConsoleReporter console) {
        try {
            server.start();
        } catch (SugException | IOException | RuntimeException e) {
            console.reportStartFailure(e);
        }
    }
}
