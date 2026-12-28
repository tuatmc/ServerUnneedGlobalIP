package dev.sugawa.serverunneedglobalip.core.signaling.http;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;

import dev.sugawa.serverunneedglobalip.core.DaemonThreads;
import dev.sugawa.serverunneedglobalip.core.TestData;
import dev.sugawa.serverunneedglobalip.core.signaling.ResponseTimeoutException;
import dev.sugawa.serverunneedglobalip.core.signaling.SignalingException;
import java.io.IOException;
import java.io.InputStream;
import java.net.InetAddress;
import java.net.Proxy;
import java.net.ProxySelector;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.FutureTask;
import java.util.concurrent.LinkedBlockingQueue;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.AutoClose;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/** Tests the HTTP client with a server that sends the given bytes. */
class HttpTransportTest {
    private static final Duration LONG = Duration.ofSeconds(4);
    private static final String OK = "HTTP/1.1 200 OK\r\n";
    private static final String CHUNKED = OK + "Transfer-Encoding: chunked\r\n\r\n";

    private final ProxySelector originalProxies = ProxySelector.getDefault();
    @AutoClose private final HttpTransport transport = new HttpTransport();

    @AutoClose
    private final ServerSocket server = new ServerSocket(0, 0, InetAddress.getByName("127.0.0.1"));

    /** First lines of the received requests. */
    private final BlockingQueue<String> requests = new LinkedBlockingQueue<>();

    HttpTransportTest() throws IOException {}

    @AfterEach
    void restoreProxies() {
        ProxySelector.setDefault(originalProxies);
    }

    /** A vertical bar stands for the end of a line. */
    @ParameterizedTest
    @CsvSource({
        "200, abc, HTTP/1.1 200 OK|content-length:3||abcdef",
        "404, abcde, HTTP/1.1 404|Transfer-Encoding: Chunked|Content-Length: 1||3;x=y|abc|2|de|0||",
        "200, abc, HTTP/1.0 200 OK||abc",
        "200, abc, HTTP/1.1 103 Early Hints|Link: x||HTTP/1.1 200 OK|Content-Length: 3||abc",
        "204, '', HTTP/1.1 204 No Content||abc",
    })
    void readsEveryBodyForm(int status, String body, String response) throws Exception {
        respond(response.replace("|", "\r\n"));

        HttpTransport.Reply reply = send(LONG);
        assertEquals(status, reply.status());
        assertEquals(body, reply.body());
        assertEquals("GET /x?y=z HTTP/1.1", requests.take());
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "",
                "SSH-2.0-x\r\n\r\n",
                OK + "header without colon\r\n\r\n",
                OK + "Content-Length: 9\r\n\r\nshort",
                OK + "Content-Length: -1\r\n\r\n",
                OK + "Content-Length: 131073\r\n\r\n",
                CHUNKED + "5\r\nab",
                CHUNKED + "1\r\nab\r\n0\r\n\r\n",
                CHUNKED + "x\r\n",
                CHUNKED + "20001\r\n",
            })
    void rejectsBrokenResponses(String response) throws Exception {
        respond(response);
        assertBroken();
    }

    @Test
    void limitsHeadersAndBodyOfUnknownLength() throws Exception {
        respond(OK + TestData.repeat("a: b\r\n", ResponseReader.MAX_HEAD_BYTES / 6) + "\r\n");
        assertBroken();
        respond(OK + "\r\n" + TestData.repeat("x", HttpTransport.MAX_BODY_BYTES + 1));
        assertBroken();
    }

    @Test
    void closeCancelsRequestsThatWait() throws Exception {
        assertThrows(ResponseTimeoutException.class, () -> send(Duration.ofMillis(50)));
        server.accept().close();

        FutureTask<Void> waiting =
                new FutureTask<>(() -> {
                    assertCanceled();
                    return null;
                });
        DaemonThreads.start("test-request", waiting);
        Socket accepted = server.accept();
        transport.close();
        waiting.get();
        accepted.close();
        assertCanceled();
    }

    @Test
    void usesOnlyHttpProxies() throws Exception {
        useProxy(Proxy.Type.SOCKS);
        respond(OK + "\r\ndirect");
        assertEquals("direct", send(LONG).body());
        requests.take();

        useProxy(Proxy.Type.HTTP);
        respond(OK + "\r\n", OK + "\r\nproxied");
        URI unresolvable = URI.create("http://name.invalid/");
        assertEquals("proxied", transport.send(ClientRequest.get(unresolvable), LONG).body());
        assertEquals("CONNECT name.invalid:80 HTTP/1.1", requests.take());
        assertEquals("GET / HTTP/1.1", requests.take());
    }

    @Test
    void silentProxyDoesNotKeepThread() throws Exception {
        useProxy(Proxy.Type.HTTP);
        assertThrows(ResponseTimeoutException.class, () -> send(Duration.ofMillis(100)));
        for (Thread thread : Thread.getAllStackTraces().keySet()) {
            if (thread.getName().equals("sug-client-http")) {
                thread.join(2000);
                assertFalse(thread.isAlive());
            }
        }
    }

    /** Makes the server the proxy for every request. */
    private void useProxy(Proxy.Type type) {
        Proxy proxy = new Proxy(type, server.getLocalSocketAddress());
        ProxySelector.setDefault(
                new ProxySelector() {
                    @Override
                    public List<Proxy> select(URI uri) {
                        return Collections.singletonList(proxy);
                    }

                    @Override
                    public void connectFailed(URI uri, SocketAddress address, IOException cause) {}
                });
    }

    private HttpTransport.Reply send(Duration timeout) throws SignalingException {
        URI uri = URI.create("http://127.0.0.1:" + server.getLocalPort() + "/x?y=z");
        return transport.send(ClientRequest.get(uri), timeout);
    }

    /** Checks that the request fails because of the response, not because of the time limit. */
    private void assertBroken() {
        SignalingException failure = assertThrows(SignalingException.class, () -> send(LONG));
        assertInstanceOf(IOException.class, failure.getCause());
    }

    private void assertCanceled() {
        SignalingException failure = assertThrows(SignalingException.class, () -> send(LONG));
        assertEquals("Communication with the server was canceled", failure.getMessage());
    }

    /** Accepts one connection, answers each request on it with one response, and closes it. */
    private void respond(String... responses) {
        DaemonThreads.start(
                "test-server",
                () -> {
                    try (Socket socket = server.accept()) {
                        for (String response : responses) {
                            readRequest(socket.getInputStream());
                            socket.getOutputStream()
                                    .write(response.getBytes(StandardCharsets.UTF_8));
                        }
                    } catch (IOException e) {
                        // The client closes the connection first when it rejects a response
                    }
                });
    }

    /** Reads a request without a body. */
    private void readRequest(InputStream in) throws IOException {
        requests.add(HttpLine.read(in, 1000));
        while (!HttpLine.read(in, 1000).isEmpty()) {}
    }
}
