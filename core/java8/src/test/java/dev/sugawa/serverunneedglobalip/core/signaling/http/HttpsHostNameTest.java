package dev.sugawa.serverunneedglobalip.core.signaling.http;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.sun.net.httpserver.HttpsConfigurator;
import com.sun.net.httpserver.HttpsServer;
import dev.sugawa.serverunneedglobalip.core.TestData;
import dev.sugawa.serverunneedglobalip.core.signaling.SignalingException;
import java.io.InputStream;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.security.KeyStore;
import java.time.Duration;
import javax.net.ssl.KeyManagerFactory;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLHandshakeException;
import javax.net.ssl.TrustManagerFactory;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;

/** Tests that a trusted certificate is accepted only for its own host name. */
class HttpsHostNameTest {
    private static final String PASSWORD = "password";

    @TempDir Path directory;

    @Test
    @Timeout(30)
    void rejectsTrustedCertificateOfAnotherHost() throws Exception {
        SSLContext original = SSLContext.getDefault();
        SSLContext context = contextFor("localhost");
        SSLContext.setDefault(context);
        HttpsServer server = startServer(context);
        try (HttpTransport transport = new HttpTransport()) {
            int port = server.getAddress().getPort();
            assertEquals(204, get(transport, "https://localhost:" + port + "/").status());

            SignalingException failure =
                    assertThrows(
                            SignalingException.class,
                            () -> get(transport, "https://127.0.0.1:" + port + "/"));
            assertInstanceOf(SSLHandshakeException.class, failure.getCause());
        } finally {
            server.stop(0);
            SSLContext.setDefault(original);
        }
    }

    private static HttpTransport.Reply get(HttpTransport transport, String url)
            throws SignalingException {
        return transport.send(ClientRequest.get(URI.create(url)), Duration.ofSeconds(10));
    }

    private static HttpsServer startServer(SSLContext context) throws Exception {
        HttpsServer server = HttpsServer.create(new InetSocketAddress(0), 0);
        server.setHttpsConfigurator(new HttpsConfigurator(context));
        server.createContext(
                "/",
                exchange -> {
                    exchange.sendResponseHeaders(204, -1);
                    exchange.close();
                });
        server.start();
        return server;
    }

    /** Creates TLS settings that have a certificate for the host and trust only it. */
    private SSLContext contextFor(String host) throws Exception {
        KeyStore store = KeyStore.getInstance("PKCS12");
        try (InputStream in = Files.newInputStream(generateStore(host))) {
            store.load(in, PASSWORD.toCharArray());
        }
        KeyManagerFactory keys =
                KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm());
        keys.init(store, PASSWORD.toCharArray());
        TrustManagerFactory trust =
                TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
        trust.init(store);
        SSLContext context = SSLContext.getInstance("TLS");
        context.init(keys.getKeyManagers(), trust.getTrustManagers(), null);
        return context;
    }

    /** Generates the key here, so that the repository has no private key and no expiry date. */
    private Path generateStore(String host) throws Exception {
        Path store = directory.resolve("store.p12");
        String keytool = Paths.get(System.getProperty("java.home"), "bin", "keytool").toString();
        String options =
                " -genkeypair -alias test -keyalg RSA -keysize 2048 -dname CN=test"
                        + " -storetype PKCS12 -storepass "
                        + PASSWORD
                        + " -keypass "
                        + PASSWORD
                        + " -ext san=dns:"
                        + host
                        + " -keystore";
        ProcessBuilder command = new ProcessBuilder((keytool + options).split(" "));
        command.command().add(store.toString());
        Process process = command.redirectErrorStream(true).start();
        String output = new String(TestData.readAll(process.getInputStream()));
        assertEquals(0, process.waitFor(), output);
        return store;
    }
}
