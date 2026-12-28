package dev.sugawa.serverunneedglobalip.forge.client;

import com.mojang.authlib.GameProfile;
import dev.sugawa.serverunneedglobalip.core.LogText;
import io.netty.buffer.Unpooled;
import java.io.IOException;
import java.util.Optional;
import java.util.StringJoiner;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.resources.I18n;
import net.minecraft.network.PacketBuffer;
import net.minecraft.network.ServerStatusResponse;
import net.minecraft.network.status.server.SServerInfoPacket;
import net.minecraft.util.text.TextFormatting;
import net.minecraftforge.fml.client.ClientHooks;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/** Shows a status received over https in the same way as vanilla shows the one of a normal ping. */
final class HttpStatus {
    /** Logger. */
    private static final Logger LOGGER = LogManager.getLogger(HttpStatus.class);

    /**
     * Limit for writing the status. Reading checks the real limit, in characters, but Minecraft
     * before 1.19 counts the bytes when it writes.
     */
    private static final int MAX_BYTES = 32767 * 4;

    /** Start of the text that contains an icon. */
    private static final String ICON_PREFIX = "data:image/png;base64,";

    private HttpStatus() {}

    /**
     * Puts the status into the entry and returns true. If the status cannot be read, does nothing
     * and returns false.
     */
    static boolean show(ServerData data, String status) {
        Optional<ServerStatusResponse> response = decode(data.ip, status);
        response.ifPresent(decoded -> show(data, decoded));
        return response.isPresent();
    }

    /**
     * Reads the status in the same way as a normal response. Depending on how the peer built it,
     * even an Error can occur. The content from the peer is not logged.
     */
    private static Optional<ServerStatusResponse> decode(String host, String status) {
        try {
            PacketBuffer buffer = new PacketBuffer(Unpooled.buffer());
            buffer.writeUtf(status, MAX_BYTES);
            SServerInfoPacket packet = new SServerInfoPacket();
            packet.read(buffer);
            return Optional.of(packet.getStatus());
        } catch (IOException | RuntimeException | StackOverflowError | OutOfMemoryError e) {
            LOGGER.warn(
                    "Could not read the status of "
                            + LogText.of(host)
                            + ": "
                            + e.getClass().getName());
            return Optional.empty();
        }
    }

    /** Fills all fields of the entry that depend on the status. */
    private static void show(ServerData data, ServerStatusResponse status) {
        data.motd =
                status.getDescription() == null ? "" : status.getDescription().getColoredString();
        showVersion(data, status.getVersion());
        showPlayers(data, status.getPlayers());
        showIcon(data, status.getFavicon());
        ClientHooks.processForgeListPingData(status, data);
    }

    /** Shows an entry without a version as an old server. */
    private static void showVersion(ServerData data, ServerStatusResponse.Version version) {
        data.version = version == null ? I18n.get("multiplayer.status.old") : version.getName();
        data.protocol = version == null ? 0 : version.getProtocol();
    }

    /** Shows the number of players, and their names in the tooltip. */
    private static void showPlayers(ServerData data, ServerStatusResponse.Players players) {
        data.playerList = null;
        if (players == null) {
            data.status = TextFormatting.DARK_GRAY + I18n.get("multiplayer.status.unknown");
            return;
        }
        data.status =
                ""
                        + TextFormatting.GRAY
                        + players.getNumPlayers()
                        + TextFormatting.DARK_GRAY
                        + "/"
                        + TextFormatting.GRAY
                        + players.getMaxPlayers();
        GameProfile[] sample = players.getSample();
        if (sample != null && sample.length > 0) {
            data.playerList = describe(sample, players.getNumPlayers());
        }
    }

    /** Lists the names, and how many players are not listed. */
    private static String describe(GameProfile[] sample, int online) {
        StringJoiner lines = new StringJoiner("\n");
        for (GameProfile player : sample) {
            lines.add(player.getName());
        }
        if (sample.length < online) {
            lines.add(I18n.get("multiplayer.status.and_more", online - sample.length));
        }
        return lines.toString();
    }

    /** Shows the icon. An unknown format is ignored, and the icon of the last ping is kept. */
    private static void showIcon(ServerData data, String icon) {
        if (icon == null) {
            data.setIconB64(null);
        } else if (icon.startsWith(ICON_PREFIX)) {
            data.setIconB64(icon.substring(ICON_PREFIX.length()));
        } else {
            LOGGER.error("Invalid server icon (unknown format)");
        }
    }
}
