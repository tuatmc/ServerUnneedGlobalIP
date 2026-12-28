package dev.sugawa.serverunneedglobalip.core.relay;

import dev.sugawa.serverunneedglobalip.core.session.Session;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/** Mapping from the TCP source that Minecraft sees to the player's actual IP. */
public final class PlayerAddresses {
    /** Sessions by TCP source. */
    private final Map<InetSocketAddress, Session> sessions = new ConcurrentHashMap<>();

    /** Returns the actual IP. Empty if the connection is not relayed. */
    public Optional<InetAddress> find(InetSocketAddress tcpRemote) {
        return Optional.ofNullable(sessions.get(tcpRemote))
                .map(session -> session.peer().getAddress());
    }

    /**
     * Registers the session until it is discarded. If a later session uses the same port by then,
     * its entry is kept.
     */
    void register(InetSocketAddress tcpLocal, Session session) {
        sessions.put(tcpLocal, session);
        session.onClose(() -> sessions.remove(tcpLocal, session));
    }
}
