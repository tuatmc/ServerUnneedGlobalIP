package dev.sugawa.serverunneedglobalip.core.server;

import dev.sugawa.serverunneedglobalip.core.SugException;
import dev.sugawa.serverunneedglobalip.core.relay.PlayerAddresses;
import dev.sugawa.serverunneedglobalip.core.relay.ServerRelay;
import dev.sugawa.serverunneedglobalip.core.session.Role;
import dev.sugawa.serverunneedglobalip.core.session.Session;
import dev.sugawa.serverunneedglobalip.core.session.SessionManager;
import dev.sugawa.serverunneedglobalip.core.signaling.http.HttpConnectRequest;
import dev.sugawa.serverunneedglobalip.core.stun.NatChecker;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.util.Optional;

/** Connects Minecraft and a player who sent a connect request. */
final class PlayerConnector {
    /** Source of the global address. */
    private final NatChecker nat;

    /** Where sessions are created. */
    private final SessionManager sessions;

    /** TCP port that Minecraft listens on. */
    private final int minecraftPort;

    /** Where the player's actual IP is registered. */
    private final PlayerAddresses addresses;

    PlayerConnector(
            NatChecker nat, SessionManager sessions, int minecraftPort, PlayerAddresses addresses) {
        this.nat = nat;
        this.sessions = sessions;
        this.minecraftPort = minecraftPort;
        this.addresses = addresses;
    }

    /**
     * Responds with the current global address and connects by hole punching. Empty for a client on
     * the same LAN, because it connects directly.
     */
    Optional<Session> connect(HttpConnectRequest request) throws SugException, IOException {
        InetSocketAddress global = nat.check();
        request.respond(global);
        if (global.getAddress().equals(request.client().getAddress())) {
            return Optional.empty();
        }
        return Optional.of(sessions.connect(request.client(), Role.SERVER));
    }

    /** Starts the relay to Minecraft. */
    void relay(Session session) throws IOException {
        ServerRelay.start(session, minecraftPort, addresses);
    }
}
