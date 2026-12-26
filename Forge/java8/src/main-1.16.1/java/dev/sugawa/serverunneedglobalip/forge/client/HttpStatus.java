package dev.sugawa.serverunneedglobalip.forge.client;

import com.mojang.authlib.GameProfile;
import dev.sugawa.serverunneedglobalip.core.LogText;
import io.netty.buffer.Unpooled;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.resources.I18n;
import net.minecraft.network.PacketBuffer;
import net.minecraft.network.ServerStatusResponse;
import net.minecraft.network.status.server.SServerInfoPacket;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.StringTextComponent;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.util.text.TranslationTextComponent;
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
     *
     * @param onIconChange called if the icon differs from the one of the last ping
     */
    static boolean show(ServerData data, String status, Runnable onIconChange) {
        Optional<ServerStatusResponse> response = decode(data.serverIP, status);
        response.ifPresent(decoded -> show(data, decoded, onIconChange));
        return response.isPresent();
    }

    /**
     * Reads the status in the same way as a normal response. Depending on how the peer built it,
     * even an Error can occur. The content from the peer is not logged.
     */
    private static Optional<ServerStatusResponse> decode(String host, String status) {
        try {
            PacketBuffer buffer = new PacketBuffer(Unpooled.buffer());
            buffer.writeString(status, MAX_BYTES);
            SServerInfoPacket packet = new SServerInfoPacket();
            packet.readPacketData(buffer);
            return Optional.of(packet.getResponse());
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
    private static void show(ServerData data, ServerStatusResponse status, Runnable onIconChange) {
        data.serverMOTD =
                status.getServerDescription() == null
                        ? StringTextComponent.EMPTY
                        : status.getServerDescription();
        showVersion(data, status.getVersion());
        showPlayers(data, status.getPlayers());
        String icon = iconOf(status);
        if (!Objects.equals(icon, data.getBase64EncodedIconData())) {
            data.setBase64EncodedIconData(icon);
            onIconChange.run();
        }
        ClientHooks.processForgeListPingData(status, data);
    }

    /** Shows an entry without a version as an old server. */
    private static void showVersion(ServerData data, ServerStatusResponse.Version version) {
        data.gameVersion =
                version == null
                        ? new TranslationTextComponent("multiplayer.status.old")
                        : new StringTextComponent(version.getName());
        data.version = version == null ? 0 : version.getProtocol();
    }

    /** Shows the number of players, and their names in the tooltip. */
    private static void showPlayers(ServerData data, ServerStatusResponse.Players players) {
        data.playerList = null;
        if (players == null) {
            data.populationInfo = unknownPlayerCount();
            return;
        }
        data.populationInfo =
                new StringTextComponent(
                        ""
                                + TextFormatting.GRAY
                                + players.getOnlinePlayerCount()
                                + TextFormatting.DARK_GRAY
                                + "/"
                                + TextFormatting.GRAY
                                + players.getMaxPlayers());
        GameProfile[] sample = players.getPlayers();
        if (sample != null && sample.length > 0) {
            data.playerList = describe(sample, players.getOnlinePlayerCount());
        }
    }

    /** Lists the names, and how many players are not listed. */
    private static List<ITextComponent> describe(GameProfile[] sample, int online) {
        List<ITextComponent> lines = new ArrayList<>();
        for (GameProfile player : sample) {
            lines.add(new StringTextComponent(player.getName()));
        }
        if (sample.length < online) {
            lines.add(
                    new TranslationTextComponent(
                            "multiplayer.status.and_more", online - sample.length));
        }
        return lines;
    }

    /** Returns what vanilla shows when the number of players is unknown. */
    static ITextComponent unknownPlayerCount() {
        return new StringTextComponent(
                TextFormatting.DARK_GRAY + I18n.format("multiplayer.status.unknown"));
    }

    /** Returns the icon in Base64. Null if there is none, or if its format is unknown. */
    private static String iconOf(ServerStatusResponse status) {
        String icon = status.getFavicon();
        if (icon == null) {
            return null;
        }
        if (icon.startsWith(ICON_PREFIX)) {
            return icon.substring(ICON_PREFIX.length());
        }
        LOGGER.error("Invalid server icon (unknown format)");
        return null;
    }
}
