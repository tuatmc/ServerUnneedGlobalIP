package dev.sugawa.serverunneedglobalip.forge.client;

import dev.sugawa.serverunneedglobalip.core.client.ListedServer;
import dev.sugawa.serverunneedglobalip.core.client.SugClient;
import dev.sugawa.serverunneedglobalip.core.client.TargetServer;
import dev.sugawa.serverunneedglobalip.minecraft.client.ConnectionFailure;
import dev.sugawa.serverunneedglobalip.minecraft.client.HttpModePing;
import dev.sugawa.serverunneedglobalip.minecraft.client.Message;
import java.net.UnknownHostException;
import java.util.Optional;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.network.ServerPinger;
import net.minecraft.client.resources.I18n;
import net.minecraft.util.text.TextFormatting;

/** Status ping of the server list that also finds servers exposed over https. */
final class SugServerPinger extends ServerPinger {
    /** Does the vanilla status pings. It may be the one of another mod. */
    private final ServerPinger normal;

    SugServerPinger(ServerPinger normal) {
        this.normal = normal;
    }

    /**
     * Called on a thread for status pings, not on the render thread. If the address may be a server
     * exposed over https, does the vanilla status ping first. If it does not connect in time, also
     * tries https and blocks until the fetched information is shown or, if there is none, until the
     * vanilla status ping ends.
     */
    @Override
    public void pingServer(ServerData data) throws UnknownHostException {
        if (!SugClient.mayBeHttpServer(data.ip)) {
            normal.pingServer(data);
            return;
        }
        HttpModePing.ping(
                new TargetServer(data.ip, Optional.empty()),
                () -> normal.pingServer(data),
                listed -> show(data, listed));
    }

    @Override
    public void tick() {
        normal.tick();
    }

    @Override
    public void removeAll() {
        normal.removeAll();
    }

    /**
     * Puts the fetched information into the entry. Unlike with Mixin, the ping cannot be hidden, so
     * it is the time of the answer over https.
     */
    private static void show(ServerData data, ListedServer server) {
        Optional<String> status = server.info().status();
        if (!status.isPresent() || !HttpStatus.show(data, status.get())) {
            showUnknownPlayerCount(data);
        }
        server.natFailure().ifPresent(cause -> showNatFailure(data, cause));
        data.ping = server.answerTime().toMillis();
    }

    /**
     * Replaces the player count with what vanilla shows when the count is unknown. The version is
     * not changed and not shown as different.
     */
    private static void showUnknownPlayerCount(ServerData data) {
        data.playerList = null;
        data.status = TextFormatting.DARK_GRAY + I18n.get("multiplayer.status.unknown");
    }

    /**
     * Replaces the player count with a short warning. The tooltip lists the reason, the player
     * count and the player names, in this order.
     */
    private static void showNatFailure(ServerData data, Exception cause) {
        ConnectionFailure.log(data.ip, cause);
        Message reason = ConnectionFailure.describe(cause);
        String players = data.playerList == null ? "" : "\n" + data.playerList;
        data.playerList = I18n.get(reason.key(), reason.details()) + "\n" + data.status + players;
        data.status = TextFormatting.RED + I18n.get("serverunneedglobalip.status.nat_failed");
    }
}
