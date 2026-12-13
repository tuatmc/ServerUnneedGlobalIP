package dev.sugawa.serverunneedglobalip.core.signaling.http;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import dev.sugawa.serverunneedglobalip.core.signaling.ServerInfo;
import dev.sugawa.serverunneedglobalip.core.signaling.ServerInfoJson;
import dev.sugawa.serverunneedglobalip.core.signaling.SignalingException;
import java.io.IOException;

/** {@code GET /serverinfo}に, 最後に公開したserverinfoを返す. */
final class ServerInfoHandler implements HttpHandler {
    /** パス. */
    static final String PATH = "/serverinfo";

    /** Ntfyモードと同じ本文. */
    private volatile String json;

    /** 返す内容を変える. */
    void update(ServerInfo info) throws SignalingException {
        json = ServerInfoJson.encode(info);
    }

    /** 1件の要求に答える. */
    @Override
    public void handle(HttpExchange exchange) throws IOException {
        try (exchange) {
            if (HttpReplies.accepts(exchange, PATH, "GET")) {
                HttpReplies.send(exchange, HttpReplies.OK, json);
            }
        }
    }
}
