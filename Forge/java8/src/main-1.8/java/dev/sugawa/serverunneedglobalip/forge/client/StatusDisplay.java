package dev.sugawa.serverunneedglobalip.forge.client;

import com.mojang.authlib.GameProfile;
import java.util.Arrays;
import java.util.stream.Collectors;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.network.ServerStatusResponse;
import net.minecraft.util.EnumChatFormatting;
import net.minecraftforge.fml.client.FMLClientHandler;

/** Shows a status in the server list in the same way as {@code OldServerPinger} does. */
final class StatusDisplay {
    /** Start of an icon that Minecraft can show. */
    private static final String ICON_PREFIX = "data:image/png;base64,";

    private StatusDisplay() {}

    /** Puts the status into the entry, with the mark of Forge. */
    static void show(ServerData entry, ServerStatusResponse status) {
        entry.serverMOTD =
                status.getServerDescription() == null
                        ? ""
                        : status.getServerDescription().getFormattedText();
        showVersion(entry, status.getProtocolVersionInfo());
        showPlayers(entry, status.getPlayerCountData());
        showIcon(entry, status.getFavicon());
        FMLClientHandler.instance().bindServerListData(entry, status);
    }

    /** Returns what vanilla shows for an unknown player count. */
    static String unknownPlayerCount() {
        return EnumChatFormatting.DARK_GRAY + "???";
    }

    /** Shows the version. The list shows it only if it is not the one of this Minecraft. */
    private static void showVersion(
            ServerData entry, ServerStatusResponse.MinecraftProtocolVersionIdentifier version) {
        entry.gameVersion = version == null ? "Old" : version.getName();
        entry.version = version == null ? 0 : version.getProtocol();
    }

    /** Shows the player count, and the names in the tooltip. */
    private static void showPlayers(
            ServerData entry, ServerStatusResponse.PlayerCountData players) {
        entry.playerList = players == null ? null : namesOf(players);
        entry.populationInfo =
                players == null
                        ? unknownPlayerCount()
                        : EnumChatFormatting.GRAY.toString()
                                + players.getOnlinePlayerCount()
                                + EnumChatFormatting.DARK_GRAY
                                + "/"
                                + EnumChatFormatting.GRAY
                                + players.getMaxPlayers();
    }

    /** Returns one name per line, or null if the server sent none. */
    private static String namesOf(ServerStatusResponse.PlayerCountData players) {
        GameProfile[] sample = players.getPlayers();
        if (sample == null || sample.length == 0) {
            return null;
        }
        String names =
                Arrays.stream(sample).map(GameProfile::getName).collect(Collectors.joining("\n"));
        int others = players.getOnlinePlayerCount() - sample.length;
        return others > 0 ? names + "\n... and " + others + " more ..." : names;
    }

    /** Shows the icon, or none if the server has none that Minecraft can show. */
    private static void showIcon(ServerData entry, String icon) {
        boolean isPng = icon != null && icon.startsWith(ICON_PREFIX);
        entry.setBase64EncodedIconData(isPng ? icon.substring(ICON_PREFIX.length()) : null);
    }
}
