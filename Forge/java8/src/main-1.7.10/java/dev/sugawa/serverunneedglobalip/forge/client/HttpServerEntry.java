package dev.sugawa.serverunneedglobalip.forge.client;

import dev.sugawa.serverunneedglobalip.core.LogText;
import dev.sugawa.serverunneedglobalip.core.client.ListedServer;
import dev.sugawa.serverunneedglobalip.forge.StatusBuffer;
import dev.sugawa.serverunneedglobalip.minecraft.client.ConnectionFailure;
import java.io.IOException;
import java.util.Objects;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.network.ServerStatusResponse;
import net.minecraft.network.status.server.S00PacketServerInfo;
import net.minecraft.util.EnumChatFormatting;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/** Puts the fetched information into the server list entry of a server exposed over https. */
final class HttpServerEntry {
    /** Logger. */
    private static final Logger LOGGER = LogManager.getLogger(HttpServerEntry.class);

    private HttpServerEntry() {}

    /** Puts the information into the entry. The ping is the time of the answer over https. */
    static void show(ServerData entry, ListedServer server) {
        if (!server.info().status().filter(json -> showStatus(entry, json)).isPresent()) {
            showUnknownPlayerCount(entry);
        }
        server.natFailure().ifPresent(cause -> showNatFailure(entry, cause));
        entry.pingToServer = server.answerTime().toMillis();
    }

    /**
     * Shows the status in the same way as a normal one, and returns true. Returns false if it
     * cannot be read. Depending on how the peer built it, even an Error can occur. The content from
     * the peer is not logged.
     */
    private static boolean showStatus(ServerData entry, String json) {
        try {
            StatusDisplay.show(entry, read(json));
            return true;
        } catch (IOException | RuntimeException | StackOverflowError | OutOfMemoryError e) {
            LOGGER.warn(
                    "Could not read the status of "
                            + LogText.of(entry.serverIP)
                            + ": "
                            + e.getClass().getName());
            return false;
        }
    }

    /** Reads the status with the packet of a normal one, because Forge reads its part there. */
    private static ServerStatusResponse read(String json) throws IOException {
        S00PacketServerInfo packet = new S00PacketServerInfo();
        packet.readPacketData(new StatusBuffer(json));
        return packet.func_149294_c();
    }

    /**
     * Replaces the player count with what vanilla shows when the count is unknown. The version is
     * not changed and not shown as different.
     */
    private static void showUnknownPlayerCount(ServerData entry) {
        entry.playerList = null;
        entry.populationInfo = StatusDisplay.unknownPlayerCount();
    }

    /**
     * Replaces the player count with a short warning. The tooltip lists the reason, the player
     * count and the player names, in this order.
     */
    private static void showNatFailure(ServerData entry, Exception cause) {
        ConnectionFailure.log(entry.serverIP, cause);
        String reason = Texts.of(ConnectionFailure.describe(cause));
        entry.playerList =
                Stream.of(reason, entry.populationInfo, entry.playerList)
                        .filter(Objects::nonNull)
                        .collect(Collectors.joining("\n"));
        entry.populationInfo =
                EnumChatFormatting.RED + Texts.translate("serverunneedglobalip.status.nat_failed");
    }
}
