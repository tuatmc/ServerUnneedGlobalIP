package dev.sugawa.serverunneedglobalip.core.signaling.http;

import com.sun.net.httpserver.Filter;
import com.sun.net.httpserver.HttpExchange;
import dev.sugawa.serverunneedglobalip.core.signaling.ConnectionIdFilter;
import java.io.IOException;

/** 接続のIDで断る相手には, 何も処理せず, 無いパスと同じ応答を返す. IDが要ることは知らせない. */
final class ConnectionIdGate extends Filter {
    /** 答える相手の選び方. */
    private final ConnectionIdFilter filter;

    ConnectionIdGate(ConnectionIdFilter filter) {
        this.filter = filter;
    }

    /** 受け入れる相手の要求だけを先に進める. */
    @Override
    public void doFilter(HttpExchange exchange, Chain chain) throws IOException {
        if (filter.accepts(ConnectionIdQuery.read(exchange.getRequestURI()))) {
            chain.doFilter(exchange);
            return;
        }
        try (exchange) {
            HttpReplies.sendNotFound(exchange);
        }
    }

    /** このフィルタの説明. */
    @Override
    public String description() {
        return "connection id";
    }
}
