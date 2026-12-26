package dev.sugawa.serverunneedglobalip.core.signaling.http;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.sun.net.httpserver.HttpServer;
import dev.sugawa.serverunneedglobalip.core.DaemonThreads;
import dev.sugawa.serverunneedglobalip.core.TestData;
import dev.sugawa.serverunneedglobalip.core.signaling.ConnectionIdFilter;
import dev.sugawa.serverunneedglobalip.core.signaling.ResponseTimeoutException;
import dev.sugawa.serverunneedglobalip.core.signaling.ServerAddresses;
import dev.sugawa.serverunneedglobalip.core.signaling.ServerInfo;
import dev.sugawa.serverunneedglobalip.core.signaling.ServerInfoJson;
import dev.sugawa.serverunneedglobalip.core.signaling.ServerInfoNotFoundException;
import dev.sugawa.serverunneedglobalip.core.signaling.SignalingException;
import dev.sugawa.serverunneedglobalip.core.signaling.SignalingLimitException;
import java.io.IOException;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.SocketException;
import java.net.URI;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Optional;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CountDownLatch;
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
            Optional.of("{\"a\":\"" + TestData.repeat("あ", 32767 - 8) + "\"}");

    private static final Duration TIMEOUT = Duration.ofSeconds(2);

    private final AtomicLong now = new AtomicLong();
    private volatile Optional<String> status = Optional.empty();
    private volatile ConnectionIdFilter connectionIds = id -> true;
    private HttpServerSignaling server = newServer(new HandlerThreads(1, 4, TIMEOUT));
    private final HttpTransport transport = new HttpTransport();
    private final BlockingQueue<Consumer<HttpConnectRequest>> behaviors =
            new LinkedBlockingQueue<>();
    private HttpClientSignaling client;

    @AfterEach
    void close() {
        server.close();
        transport.close();
    }

    @Test
    void exchangesServerInfoAndAddresses() throws Exception {
        start();
        assertServerInfo(ADDRESSES, client.fetchServerInfo());
        ServerAddresses updated = new ServerAddresses(SERVER, SERVER);
        server.publish(updated);
        status = LARGEST_STATUS;
        assertServerInfo(updated, client.fetchServerInfo());

        BlockingQueue<InetSocketAddress> clients = new LinkedBlockingQueue<>();
        behaviors.add(request -> respondLater(request, clients));
        assertEquals(SERVER, client.request(CLIENT, TIMEOUT));
        assertEquals(Arrays.asList(CLIENT), new ArrayList<>(clients));
    }

    @Test
    void limitsRequestsWithoutSourceAddress() throws Exception {
        start();
        behaviors.add(HttpConnectRequest::refuse);
        assertThrows(SignalingLimitException.class, () -> client.request(CLIENT, TIMEOUT));
        behaviors.add(HttpConnectRequest::fail);
        assertThrows(ResponseTimeoutException.class, () -> client.request(CLIENT, TIMEOUT));

        now.addAndGet(1);
        HttpURLConnection limited = send("POST", "/connect", "{}");
        assertEquals(429, limited.getResponseCode());
        assertEquals("5", limited.getHeaderField("Retry-After"));
        now.addAndGet(Duration.ofSeconds(5).toNanos());
        behaviors.add(request -> respondLater(request, new LinkedBlockingQueue<>()));
        assertEquals(SERVER, client.request(CLIENT, TIMEOUT));
    }

    @Test
    void slowRequestsDoNotHoldTheOnlyThread() throws Exception {
        server.close();
        server = newServer(new HandlerThreads(1, 4, Duration.ofMillis(500)));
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
            assertServerInfo(ADDRESSES, client.fetchServerInfo());
        }
        behaviors.add(request -> respondAfter(request, Duration.ofMillis(700)));
        assertEquals(SERVER, client.request(CLIENT, TIMEOUT));
    }

    @Test
    void rejectsInvalidRequestsWithStatus() throws Exception {
        start();
        String tooLarge = TestData.repeat("x", ConnectHandler.MAX_BODY_BYTES + 1);
        String badAddress = "{\"client_ip\":\"a\",\"client_port\":\"1\"}";
        assertEquals(405, get("/connect").getResponseCode());
        assertEquals(405, send("POST", "/serverinfo", "").getResponseCode());
        assertEquals(404, get("/serverinfo/x").getResponseCode());
        assertEquals(413, send("POST", "/connect", tooLarge).getResponseCode());
        assertEquals(400, send("POST", "/connect", badAddress).getResponseCode());
    }

    @Test
    void closesConnectionWhenQueueIsFull() throws Exception {
        server.close();
        HandlerThreads handlers = new HandlerThreads(1, 1, TIMEOUT);
        server = newServer(handlers);
        start();
        CountDownLatch started = new CountDownLatch(2);
        CountDownLatch release = new CountDownLatch(1);
        for (int i = 0; i < 2; i++) {
            handlers.execute(() -> {
                started.countDown();
                await(release);
            });
        }
        assertThrows(SocketException.class, () -> get("/serverinfo").getResponseCode());

        release.countDown();
        started.await();
        assertServerInfo(ADDRESSES, client.fetchServerInfo());
    }

    @Test
    void readsBodyThatArrivesInParts() throws Exception {
        start();
        behaviors.add(request -> respondLater(request, new LinkedBlockingQueue<>()));
        byte[] body = ConnectJson.write(ConnectJson.CLIENT, CLIENT).getBytes();
        try (Socket socket = new Socket("127.0.0.1", server.address().getPort())) {
            OutputStream out = socket.getOutputStream();
            String head = "POST /connect HTTP/1.1\r\nHost: x\r\nContent-Length: " + body.length;
            out.write((head + "\r\n\r\n").getBytes());
            out.write(body, 0, 20);
            Thread.sleep(100);
            out.write(body, 20, body.length - 20);
            assertEquals("HTTP/1.1 200 OK", HttpLine.read(socket.getInputStream(), 100));
        }
    }

    @Test
    void answersOnlyAllowedConnectionIds() throws Exception {
        Optional<String> allowed = Optional.of("a b&_id=%41あ");
        connectionIds = allowed::equals;
        start();
        for (Optional<String> id : Arrays.asList(Optional.<String>empty(), Optional.of("A b"))) {
            client = clientWith(id);
            assertThrows(ServerInfoNotFoundException.class, client::fetchServerInfo);
            assertThrows(SignalingException.class, () -> client.request(CLIENT, TIMEOUT));
            assertThrows(SignalingException.class, () -> client.request(CLIENT, TIMEOUT));
        }
        byte[] blocked = notFoundBody("/serverinfo?_id=x");
        connectionIds = id -> true;
        assertArrayEquals(blocked, notFoundBody("/serverinfo/x"));

        connectionIds = allowed::equals;
        client = clientWith(allowed);
        assertServerInfo(ADDRESSES, client.fetchServerInfo());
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
        client = new HttpClientSignaling(transport, unusable, Optional.of("secret"));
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
            client =
                    new HttpClientSignaling(
                            transport, baseUri(other.getAddress()), Optional.empty());
            assertThrows(SignalingException.class, client::fetchServerInfo);
            other.removeContext("/serverinfo");
            assertThrows(ServerInfoNotFoundException.class, client::fetchServerInfo);
        } finally {
            other.stop(0);
        }
    }

    private HttpServerSignaling newServer(HandlerThreads handlers) {
        return new HttpServerSignaling(
                0,
                TIMEOUT,
                () -> status,
                id -> connectionIds.accepts(id),
                new RequestRateLimit(2, Duration.ofSeconds(5), now::get),
                handlers);
    }

    private void start() throws SignalingException {
        server.start(ADDRESSES, request -> behaviors.remove().accept(request));
        client = clientWith(Optional.empty());
    }

    private HttpClientSignaling clientWith(Optional<String> connectionId) {
        return new HttpClientSignaling(transport, baseUri(server.address()), connectionId);
    }

    /** The wait after the request was read may be longer than the time limit for reading. */
    private static void respondAfter(HttpConnectRequest request, Duration delay) {
        DaemonThreads.start(
                "test-response",
                () -> {
                    try {
                        Thread.sleep(delay.toMillis());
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
        DaemonThreads.start(
                "test-response",
                () -> {
                    try {
                        request.respond(SERVER);
                    } catch (SignalingException e) {
                        throw new IllegalStateException(e);
                    }
                });
    }

    private static void await(CountDownLatch latch) {
        try {
            latch.await();
        } catch (InterruptedException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Compares with the current status. */
    private void assertServerInfo(ServerAddresses addresses, ServerInfo actual) {
        assertEquals(
                ServerInfoJson.encode(new ServerInfo(addresses, status)),
                ServerInfoJson.encode(actual));
    }

    private HttpURLConnection get(String path) throws IOException {
        HttpURLConnection connection =
                (HttpURLConnection)
                        baseUri(server.address()).resolve(path).toURL().openConnection();
        connection.setReadTimeout((int) TIMEOUT.toMillis());
        return connection;
    }

    private byte[] notFoundBody(String path) throws IOException {
        HttpURLConnection connection = get(path);
        assertEquals(404, connection.getResponseCode());
        return TestData.readAll(connection.getErrorStream());
    }

    private HttpURLConnection send(String method, String path, String body) throws IOException {
        HttpURLConnection connection = get(path);
        connection.setRequestMethod(method);
        connection.setDoOutput(true);
        connection.getOutputStream().write(body.getBytes());
        return connection;
    }

    private static URI uriWith(String query) {
        return URI.create("/serverinfo?" + query);
    }

    private static URI baseUri(InetSocketAddress address) {
        return URI.create("http://127.0.0.1:" + address.getPort() + "/");
    }
}
