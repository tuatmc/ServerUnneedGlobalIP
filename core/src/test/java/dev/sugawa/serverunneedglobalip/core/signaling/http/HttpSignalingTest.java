package dev.sugawa.serverunneedglobalip.core.signaling.http;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.sun.net.httpserver.HttpServer;
import dev.sugawa.serverunneedglobalip.core.signaling.ConnectionIdFilter;
import dev.sugawa.serverunneedglobalip.core.signaling.ResponseTimeoutException;
import dev.sugawa.serverunneedglobalip.core.signaling.ServerAddresses;
import dev.sugawa.serverunneedglobalip.core.signaling.ServerInfo;
import dev.sugawa.serverunneedglobalip.core.signaling.ServerInfoNotFoundException;
import dev.sugawa.serverunneedglobalip.core.signaling.SignalingException;
import dev.sugawa.serverunneedglobalip.core.signaling.SignalingLimitException;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class HttpSignalingTest {
    private static final InetSocketAddress CLIENT = new InetSocketAddress("198.51.100.5", 50000);
    private static final InetSocketAddress SERVER = new InetSocketAddress("203.0.113.10", 8080);
    private static final ServerAddresses ADDRESSES =
            new ServerAddresses(SERVER, new InetSocketAddress("192.168.1.10", 25565));

    /** The maximum of 32767 characters that Minecraft can return. About 98 KB in UTF-8. */
    private static final Optional<String> LARGEST_STATUS =
            Optional.of("{\"a\":\"" + "あ".repeat(32767 - 8) + "\"}");

    private static final Duration TIMEOUT = Duration.ofSeconds(2);

    private final AtomicLong now = new AtomicLong();
    private volatile Optional<String> status = Optional.empty();
    private volatile ConnectionIdFilter connectionIds = id -> true;
    private HttpServerSignaling server = newServer(Duration.ofSeconds(5));
    private final HttpClient http = HttpClient.newHttpClient();
    private final BlockingQueue<Consumer<HttpConnectRequest>> behaviors =
            new LinkedBlockingQueue<>();
    private HttpClientSignaling client;

    @AfterEach
    void close() {
        server.close();
        http.shutdownNow();
    }

    @Test
    void exchangesServerInfoAndAddresses() throws Exception {
        start();
        assertEquals(new ServerInfo(ADDRESSES, Optional.empty()), client.fetchServerInfo());
        ServerAddresses updated = new ServerAddresses(SERVER, SERVER);
        server.publish(updated);
        status = LARGEST_STATUS;
        assertEquals(new ServerInfo(updated, LARGEST_STATUS), client.fetchServerInfo());

        BlockingQueue<InetSocketAddress> clients = new LinkedBlockingQueue<>();
        behaviors.add(request -> respondLater(request, clients));
        assertEquals(SERVER, client.request(CLIENT, TIMEOUT));
        assertEquals(List.of(CLIENT), List.copyOf(clients));
    }

    @Test
    void limitsRequestsWithoutSourceAddress() throws Exception {
        start();
        behaviors.add(HttpConnectRequest::refuse);
        assertThrows(SignalingLimitException.class, () -> client.request(CLIENT, TIMEOUT));
        behaviors.add(HttpConnectRequest::fail);
        assertThrows(ResponseTimeoutException.class, () -> client.request(CLIENT, TIMEOUT));

        HttpResponse<String> limited = post("/connect", "{}");
        assertEquals(429, limited.statusCode());
        assertEquals("5", limited.headers().firstValue("Retry-After").orElseThrow());
        now.addAndGet(Duration.ofSeconds(5).toNanos());
        behaviors.add(request -> respondLater(request, new LinkedBlockingQueue<>()));
        assertEquals(SERVER, client.request(CLIENT, TIMEOUT));
    }

    @Test
    void slowRequestsDoNotHoldTheOnlyThread() throws Exception {
        server.close();
        server = newServer(Duration.ofMillis(500));
        start();
        try (Socket partialHeader = new Socket("127.0.0.1", server.address().getPort());
                Socket missingBody = new Socket("127.0.0.1", server.address().getPort())) {
            partialHeader
                    .getOutputStream()
                    .write("GET /serverinfo HTTP/1.1\r\nHost: x\r\nX-".getBytes());
            missingBody
                    .getOutputStream()
                    .write(
                            "GET /serverinfo HTTP/1.1\r\nHost: x\r\nContent-Length: 9\r\n\r\n"
                                    .getBytes());
            assertEquals(ADDRESSES, client.fetchServerInfo().addresses());
        }
        behaviors.add(request -> respondAfter(request, Duration.ofMillis(700)));
        assertEquals(SERVER, client.request(CLIENT, TIMEOUT));
    }

    @Test
    void rejectsInvalidRequestsWithStatus() throws Exception {
        start();
        assertEquals(405, send(HttpRequest.newBuilder(uri("/connect")).GET()).statusCode());
        assertEquals(405, post("/serverinfo", "").statusCode());
        assertEquals(404, send(HttpRequest.newBuilder(uri("/serverinfo/x")).GET()).statusCode());
        assertEquals(
                413, post("/connect", "x".repeat(ConnectHandler.MAX_BODY_BYTES + 1)).statusCode());
        assertEquals(
                400, post("/connect", "{\"client_ip\":\"a\",\"client_port\":\"1\"}").statusCode());
    }

    @Test
    void answersOnlyAllowedConnectionIds() throws Exception {
        Optional<String> allowed = Optional.of("a b&_id=%41あ");
        connectionIds = allowed::equals;
        start();
        for (Optional<String> id : List.of(Optional.<String>empty(), Optional.of("A b"))) {
            client = clientWith(id);
            assertThrows(ServerInfoNotFoundException.class, client::fetchServerInfo);
            assertThrows(SignalingException.class, () -> client.request(CLIENT, TIMEOUT));
            assertThrows(SignalingException.class, () -> client.request(CLIENT, TIMEOUT));
        }
        String blocked = send(HttpRequest.newBuilder(uri("/serverinfo?_id=x")).GET()).body();
        connectionIds = id -> true;
        assertEquals(blocked, send(HttpRequest.newBuilder(uri("/serverinfo/x")).GET()).body());

        connectionIds = allowed::equals;
        client = clientWith(allowed);
        assertEquals(ADDRESSES, client.fetchServerInfo().addresses());
        behaviors.add(request -> respondLater(request, new LinkedBlockingQueue<>()));
        assertEquals(SERVER, client.request(CLIENT, TIMEOUT));
    }

    @Test
    void readsLastConnectionIdAmongOtherParameters() {
        assertEquals(Optional.empty(), ConnectionIdQuery.read(uriWith("a=_id&_id_=b")));
        assertEquals(Optional.of("b=c"), ConnectionIdQuery.read(uriWith("_id=a&_id=b=c&x=1")));
        assertEquals(Optional.of(""), ConnectionIdQuery.read(uriWith("_id")));
    }

    @Test
    void doesNotShowConnectionIdWhenUrlIsInvalid() {
        URI unusable = URI.create("https://example.1a/");
        client = new HttpClientSignaling(http, unusable, Optional.of("secret"));
        Exception failure = assertThrows(IllegalArgumentException.class, client::fetchServerInfo);
        assertFalse(failure.toString().contains("secret"));
    }

    @Test
    void clientRejectsServersOtherThanHttpMode() throws Exception {
        HttpServer other = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        byte[] page = new byte[HttpTransport.MAX_BODY_BYTES + 1];
        other.createContext(
                "/serverinfo",
                exchange -> {
                    exchange.sendResponseHeaders(200, page.length);
                    exchange.getResponseBody().write(page);
                    exchange.close();
                });
        other.start();
        try {
            client = new HttpClientSignaling(http, baseUri(other.getAddress()), Optional.empty());
            assertThrows(SignalingException.class, client::fetchServerInfo);
            other.removeContext("/serverinfo");
            assertThrows(ServerInfoNotFoundException.class, client::fetchServerInfo);
        } finally {
            other.stop(0);
        }
    }

    /** Server with one thread, where one request can use the thread for up to handlerLimit. */
    private HttpServerSignaling newServer(Duration handlerLimit) {
        return new HttpServerSignaling(
                0,
                TIMEOUT,
                () -> status,
                id -> connectionIds.accepts(id),
                new RequestRateLimit(2, Duration.ofSeconds(5), now::get),
                new HandlerThreads(1, 4, handlerLimit));
    }

    private void start() throws SignalingException {
        server.start(ADDRESSES, request -> behaviors.remove().accept(request));
        client = clientWith(Optional.empty());
    }

    private HttpClientSignaling clientWith(Optional<String> connectionId) {
        return new HttpClientSignaling(http, baseUri(server.address()), connectionId);
    }

    /** The wait after the request was read may be longer than the time limit for reading. */
    private static void respondAfter(HttpConnectRequest request, Duration delay) {
        Thread.ofPlatform()
                .start(() -> {
                    try {
                        Thread.sleep(delay);
                        request.respond(SERVER);
                    } catch (InterruptedException | SignalingException e) {
                        throw new IllegalStateException(e);
                    }
                });
    }

    /**
     * Responds on a thread other than the one that received the request, as the real server does.
     */
    private static void respondLater(
            HttpConnectRequest request, BlockingQueue<InetSocketAddress> clients) {
        clients.add(request.client());
        Thread.ofPlatform()
                .start(() -> {
                    try {
                        request.respond(SERVER);
                    } catch (SignalingException e) {
                        throw new IllegalStateException(e);
                    }
                });
    }

    private HttpResponse<String> post(String path, String body) throws Exception {
        return send(HttpRequest.newBuilder(uri(path)).POST(BodyPublishers.ofString(body)));
    }

    private HttpResponse<String> send(HttpRequest.Builder request) throws Exception {
        return http.send(request.build(), BodyHandlers.ofString());
    }

    private URI uri(String path) {
        return baseUri(server.address()).resolve(path.substring(1));
    }

    private static URI uriWith(String query) {
        return URI.create("/serverinfo?" + query);
    }

    private static URI baseUri(InetSocketAddress address) {
        return URI.create("http://127.0.0.1:" + address.getPort() + "/");
    }
}
