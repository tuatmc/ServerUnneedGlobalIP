package dev.sugawa.serverunneedglobalip.minecraft.client;

import dev.sugawa.serverunneedglobalip.core.client.ListedServer;
import dev.sugawa.serverunneedglobalip.core.client.SugClient;
import dev.sugawa.serverunneedglobalip.core.client.TargetServer;
import java.net.UnknownHostException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import net.minecraft.ChatFormatting;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.network.chat.Component;

/** Puts the fetched information into the server list entry of a server exposed over https. */
public final class SugServerPing {
    /** Ping of an entry that was reached. It is not measured, and a mixin hides it. */
    private static final long UNMEASURED_PING = 0;

    private SugServerPing() {}

    /**
     * If the address may be a server exposed over https, does the status ping and returns true.
     * Otherwise does nothing and returns false.
     *
     * <p>Does the vanilla status ping first. If it connects in time, returns and leaves the display
     * to vanilla. If not, also tries https and blocks until the fetched information is shown or, if
     * there is none, until the vanilla status ping ends.
     *
     * <p>Throws the same exception as vanilla if it is neither kind of server.
     *
     * @param normalPing does the vanilla status ping with the same arguments. Inside it, this
     *     method returns false
     */
    public static boolean pingIfSug(ServerData data, NormalPing normalPing)
            throws UnknownHostException {
        if (HttpModePing.isNormalPing()
                || StatusReplay.isReplaying()
                || !SugClient.mayBeHttpServer(data.ip)) {
            return false;
        }
        String host = ServerAddress.parseString(data.ip).getHost();
        HttpModePing.ping(
                new TargetServer(host, Optional.empty()),
                normalPing,
                listed -> show(data, host, listed, normalPing));
        return true;
    }

    /**
     * Fails the vanilla status ping if the host exists, but its SRV record leads to an unknown
     * name. Minecraft only ends the ping then, and https would not be tried.
     */
    public static void failIfTargetIsUnknown(ServerData data) throws UnknownHostException {
        if (HttpModePing.isNormalPing()
                && SrvRecord.leadsToUnknownName(ServerAddress.parseString(data.ip))) {
            throw new UnknownHostException("The SRV record leads to an unknown name");
        }
    }

    /** Puts the fetched information into the entry. */
    private static void show(
            ServerData data, String host, ListedServer server, NormalPing normalPing)
            throws UnknownHostException {
        Optional<String> status = server.info().status();
        if (!status.isPresent() || !StatusReplay.replay(host, status.get(), normalPing)) {
            showUnknownPlayerCount(data);
        }
        server.natFailure().ifPresent(cause -> showNatFailure(data, host, cause));
        data.ping = UNMEASURED_PING;
    }

    /**
     * Replaces the player count with what vanilla shows when the count is unknown. The version is
     * not changed and not shown as different.
     */
    private static void showUnknownPlayerCount(ServerData data) {
        data.playerList = Collections.emptyList();
        data.status =
                Texts.translate("multiplayer.status.unknown").withStyle(ChatFormatting.DARK_GRAY);
    }

    /**
     * Replaces the player count with a short warning. The tooltip lists the reason, the player
     * count and the player names, in this order.
     */
    private static void showNatFailure(ServerData data, String host, Exception cause) {
        ConnectionFailure.log(host, cause);
        List<Component> tooltip = new ArrayList<>();
        String reason = Texts.of(ConnectionFailure.describe(cause)).getString();
        for (String line : reason.split("\n")) {
            tooltip.add(Texts.literal(line));
        }
        tooltip.add(data.status);
        // Minecraft before 1.19.3 leaves it null if no player names were sent
        if (data.playerList != null) {
            tooltip.addAll(data.playerList);
        }
        data.playerList = tooltip;
        data.status =
                Texts.translate("serverunneedglobalip.status.nat_failed")
                        .withStyle(ChatFormatting.RED);
    }
}
