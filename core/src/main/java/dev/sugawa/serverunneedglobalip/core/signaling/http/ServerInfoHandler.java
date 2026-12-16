package dev.sugawa.serverunneedglobalip.core.signaling.http;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import dev.sugawa.serverunneedglobalip.core.signaling.ServerAddresses;
import dev.sugawa.serverunneedglobalip.core.signaling.ServerInfo;
import dev.sugawa.serverunneedglobalip.core.signaling.ServerInfoJson;
import java.io.IOException;
import java.util.Optional;
import java.util.function.Supplier;

/** {@code GET /serverinfo}に, 最後に公開したアドレスと, 要求のたびに読むstatusを返す. */
final class ServerInfoHandler implements HttpHandler {
    /** パス. */
    static final String PATH = "/serverinfo";

    /** 今のstatusの取得元. */
    private final Supplier<Optional<String>> status;

    /** 最後に公開したアドレス. */
    private volatile ServerAddresses addresses;

    ServerInfoHandler(Supplier<Optional<String>> status) {
        this.status = status;
    }

    /** 返すアドレスを変える. */
    void update(ServerAddresses newAddresses) {
        addresses = newAddresses;
    }

    /** 1件の要求に答える. */
    @Override
    public void handle(HttpExchange exchange) throws IOException {
        try (exchange) {
            if (HttpReplies.accepts(exchange, PATH, "GET")) {
                ServerInfo info = new ServerInfo(addresses, status.get());
                HttpReplies.send(exchange, HttpReplies.OK, ServerInfoJson.encode(info));
            }
        }
    }
}
