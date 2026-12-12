package dev.sugawa.serverunneedglobalip.core.signaling.ntfy;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** メモリ上の偽Ntfy. sinceに指定したidも, 実物の重複の代わりに返す. */
public final class FakeNtfy implements AutoCloseable {
    public static final String TOPIC = "test";
    private static final String PATH = "/serverunneedglobalip-" + TOPIC;

    private final HttpServer server;
    private final ExecutorService executor = Executors.newCachedThreadPool();
    private final List<JsonObject> messages = new ArrayList<>();
    private final List<String> subscribedSince = new ArrayList<>();
    private boolean limited;
    private boolean stopped;

    public FakeNtfy() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext(PATH, this::handle);
        server.setExecutor(executor);
        server.start();
    }

    public URI uri() {
        return URI.create("http://127.0.0.1:" + server.getAddress().getPort());
    }

    synchronized void limit() {
        limited = true;
    }

    synchronized List<String> subscribedSince() {
        return List.copyOf(subscribedSince);
    }

    public synchronized JsonObject add(long ageSeconds, String tags, String body) {
        JsonObject message = event("message", messages.size());
        message.addProperty("time", now() - ageSeconds);
        message.addProperty("title", "serverunneedglobalipmessage");
        message.add("tags", new Gson().toJsonTree(tags.split(",")));
        message.addProperty("message", body);
        messages.add(message);
        notifyAll();
        return message;
    }

    /** 指定したタグで送られた本文. */
    public synchronized List<String> bodies(String tag) {
        return messages.stream()
                .filter(message -> hasTags(message, tag))
                .map(message -> message.get("message").getAsString())
                .toList();
    }

    @Override
    public void close() {
        synchronized (this) {
            stopped = true;
            notifyAll();
        }
        server.stop(0);
        executor.shutdownNow();
    }

    private void handle(HttpExchange exchange) throws IOException {
        try (exchange) {
            if (isLimited()) {
                exchange.sendResponseHeaders(429, -1);
            } else if (exchange.getRequestMethod().equals("POST")) {
                receive(exchange);
            } else {
                stream(exchange, query(exchange.getRequestURI()));
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private synchronized boolean isLimited() {
        return limited;
    }

    private void receive(HttpExchange exchange) throws IOException {
        String body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
        JsonObject message = add(0, exchange.getRequestHeaders().getFirst("Tags"), body);
        exchange.sendResponseHeaders(200, 0);
        writeLine(exchange.getResponseBody(), message.toString());
    }

    private void stream(HttpExchange exchange, Map<String, String> query)
            throws IOException, InterruptedException {
        boolean poll = query.containsKey("poll");
        exchange.sendResponseHeaders(200, 0);
        OutputStream out = exchange.getResponseBody();
        if (!poll) {
            recordSubscription(query.get("since"));
            writeLine(out, event("open", -1).toString());
            writeLine(out, "{broken");
            writeLine(out, "x".repeat(1_000_000));
        }
        int next = firstIndex(query.get("since"));
        for (JsonObject m = take(next, poll); m != null; m = take(++next, poll)) {
            if (hasTags(m, query.get("tags"))) {
                writeLine(out, m.toString());
            }
        }
    }

    private synchronized void recordSubscription(String since) {
        subscribedSince.add(since);
    }

    private synchronized JsonObject take(int index, boolean poll) throws InterruptedException {
        while (index >= messages.size() && !poll && !stopped) {
            wait();
        }
        return index < messages.size() ? messages.get(index) : null;
    }

    private static int firstIndex(String since) {
        return since.equals("all") ? 0 : Integer.parseInt(since.substring(2));
    }

    private static boolean hasTags(JsonObject message, String tags) {
        List<String> actual = new ArrayList<>();
        message.getAsJsonArray("tags").forEach(tag -> actual.add(tag.getAsString()));
        return actual.containsAll(List.of(tags.split(",")));
    }

    private static Map<String, String> query(URI uri) {
        Map<String, String> query = new HashMap<>();
        for (String pair : uri.getRawQuery().split("&")) {
            String[] parts = pair.split("=", 2);
            query.put(parts[0], URLDecoder.decode(parts[1], StandardCharsets.UTF_8));
        }
        return query;
    }

    private static JsonObject event(String name, int index) {
        JsonObject event = new JsonObject();
        event.addProperty("id", "id" + index);
        event.addProperty("time", now());
        event.addProperty("event", name);
        return event;
    }

    private static long now() {
        return System.currentTimeMillis() / 1000;
    }

    private static void writeLine(OutputStream out, String line) throws IOException {
        out.write((line + "\n").getBytes(StandardCharsets.UTF_8));
        out.flush();
    }
}
