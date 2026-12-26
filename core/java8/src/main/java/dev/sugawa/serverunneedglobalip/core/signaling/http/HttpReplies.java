package dev.sugawa.serverunneedglobalip.core.signaling.http;

import com.google.gson.JsonObject;
import com.sun.net.httpserver.HttpExchange;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;

/** Helper that sends HTTP responses. Every body is JSON. */
final class HttpReplies {
    /** Success. */
    static final int OK = 200;

    /** Unreadable body. */
    static final int BAD_REQUEST = 400;

    /** Path that does not exist. */
    static final int NOT_FOUND = 404;

    /** Method that is not allowed. */
    static final int METHOD_NOT_ALLOWED = 405;

    /** Body that is too large. */
    static final int CONTENT_TOO_LARGE = 413;

    /** Limit on accepted requests. */
    static final int TOO_MANY_REQUESTS = 429;

    /** Server that could not reply. */
    static final int SERVICE_UNAVAILABLE = 503;

    private HttpReplies() {}

    /** Returns true if the path and the method match. Otherwise sends 404 or 405. */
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

    /** Replies that the path does not exist. */
    static void sendNotFound(HttpExchange exchange) throws IOException {
        sendError(exchange, NOT_FOUND, "not found");
    }

    /** Sends {@code {"error":"<message>"}}. */
    static void sendError(HttpExchange exchange, int status, String message) throws IOException {
        send(exchange, status, errorBody(message));
    }

    /** Returns {@code {"error":"<message>"}}. */
    static String errorBody(String message) {
        JsonObject json = new JsonObject();
        json.addProperty("error", message);
        return json.toString();
    }

    /** Sends JSON. Keeps tunnels and browsers from caching it. */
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
