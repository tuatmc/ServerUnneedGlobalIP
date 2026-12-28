package dev.sugawa.serverunneedglobalip.core.signaling.http;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import dev.sugawa.serverunneedglobalip.core.signaling.ServerAddresses;
import dev.sugawa.serverunneedglobalip.core.signaling.ServerInfo;
import dev.sugawa.serverunneedglobalip.core.signaling.ServerInfoJson;
import java.io.IOException;
import java.util.Optional;
import java.util.function.Supplier;

/**
 * Handler that answers {@code GET /serverinfo} with the last published addresses and the status,
 * which is read for every request.
 */
final class ServerInfoHandler implements HttpHandler {
    /** Path. */
    static final String PATH = "/serverinfo";

    /** Source of the current status. */
    private final Supplier<Optional<String>> status;

    /** Last published addresses. */
    private volatile ServerAddresses addresses;

    ServerInfoHandler(Supplier<Optional<String>> status) {
        this.status = status;
    }

    /** Changes the addresses to return. */
    void update(ServerAddresses newAddresses) {
        addresses = newAddresses;
    }

    /** Answers one request. */
    @Override
    public void handle(HttpExchange exchange) throws IOException {
        try {
            if (HttpReplies.accepts(exchange, PATH, "GET")) {
                ServerInfo info = new ServerInfo(addresses, status.get());
                HttpReplies.send(exchange, HttpReplies.OK, ServerInfoJson.encode(info));
            }
        } finally {
            exchange.close();
        }
    }
}
