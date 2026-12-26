package dev.sugawa.serverunneedglobalip.minecraft.server;

import java.net.InetSocketAddress;
import java.util.Optional;

/** What this mod needs from the running Minecraft server. Its names differ between versions. */
public interface RunningServer {
    /**
     * Returns the address that is actually listened on. Even if server-port is 0, it has the port
     * assigned by the OS.
     */
    InetSocketAddress tcpAddress();

    /**
     * Returns the JSON that Minecraft returns to a normal status ping, including what the loader
     * adds. It may be longer than a normal status ping can carry. Empty when Minecraft does not
     * answer normal status pings. Can be called from any thread.
     */
    Optional<String> status();

    /** Returns whether the server is stopping, also after a crash. */
    boolean isStopping();

    /** Returns whether Minecraft writes the IPs of the players to the log. */
    boolean logsIps();
}
