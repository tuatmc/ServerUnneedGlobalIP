package dev.sugawa.serverunneedglobalip.core.signaling.http;

import com.google.gson.JsonObject;
import com.sun.net.httpserver.HttpExchange;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;

/** HTTPの応答を返す. 本文はどれもJSON. */
final class HttpReplies {
    /** 成功. */
    static final int OK = 200;

    /** 本文が読めない. */
    static final int BAD_REQUEST = 400;

    /** 無いパス. */
    static final int NOT_FOUND = 404;

    /** 使えないメソッド. */
    static final int METHOD_NOT_ALLOWED = 405;

    /** 本文が大きすぎる. */
    static final int CONTENT_TOO_LARGE = 413;

    /** 受け付けの制限. */
    static final int TOO_MANY_REQUESTS = 429;

    /** サーバが返信できなかった. */
    static final int SERVICE_UNAVAILABLE = 503;

    private HttpReplies() {}

    /** パスとメソッドが合えばtrue. 合わなければ404か405を返す. */
    static boolean accepts(HttpExchange exchange, String path, String method) throws IOException {
        if (!exchange.getRequestURI().getPath().equals(path)) {
            sendNotFound(exchange);
            return false;
        }
        if (!exchange.getRequestMethod().equals(method)) {
            exchange.getResponseHeaders().set("Allow", method);
            sendError(exchange, METHOD_NOT_ALLOWED, "method not allowed");
            return false;
        }
        return true;
    }

    /** 無いパスとして返す. */
    static void sendNotFound(HttpExchange exchange) throws IOException {
        sendError(exchange, NOT_FOUND, "not found");
    }

    /** {@code {"error":"<message>"}}を返す. */
    static void sendError(HttpExchange exchange, int status, String message) throws IOException {
        JsonObject json = new JsonObject();
        json.addProperty("error", message);
        send(exchange, status, json.toString());
    }

    /** JSONを返す. トンネルやブラウザにキャッシュさせない. */
    static void send(HttpExchange exchange, int status, String json) throws IOException {
        byte[] body = json.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
        exchange.getResponseHeaders().set("Cache-Control", "no-store");
        exchange.sendResponseHeaders(status, body.length);
        try (OutputStream out = exchange.getResponseBody()) {
            out.write(body);
        }
    }
}
