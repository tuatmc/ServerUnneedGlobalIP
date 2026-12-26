package dev.sugawa.serverunneedglobalip.core.signaling.http;

import com.sun.net.httpserver.Filter;
import com.sun.net.httpserver.HttpExchange;
import dev.sugawa.serverunneedglobalip.core.signaling.ConnectionIdFilter;
import java.io.IOException;

/**
 * Filter that gives peers refused by connection ID the same response as a missing path, without
 * processing anything. Does not reveal that an ID is required.
 */
final class ConnectionIdGate extends Filter {
    /** Filter that chooses which peers to answer. */
    private final ConnectionIdFilter filter;

    ConnectionIdGate(ConnectionIdFilter filter) {
        this.filter = filter;
    }

    /** Passes on only requests from accepted peers. */
    @Override
    public void doFilter(HttpExchange exchange, Chain chain) throws IOException {
        if (filter.accepts(ConnectionIdQuery.read(exchange.getRequestURI()))) {
            chain.doFilter(exchange);
            return;
        }
        try {
            HttpReplies.sendNotFound(exchange);
        } finally {
            exchange.close();
        }
    }

    /** Returns the description of this filter. */
    @Override
    public String description() {
        return "connection id";
    }
}
