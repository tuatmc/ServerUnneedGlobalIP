package dev.sugawa.serverunneedglobalip.core.srvus;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Tests that floods of connections and data, which anyone can cause, are refused without blocking.
 */
class HttpSocketsTest {
    private final HttpSockets sockets = new HttpSockets();

    private ServerSocket http;

    @BeforeEach
    void setUp() throws IOException {
        http = new ServerSocket(0, HttpSockets.MAX_SOCKETS * 2, InetAddress.getLoopbackAddress());
    }

    @AfterEach
    void tearDown() throws IOException {
        sockets.close();
        http.close();
    }

    @Test
    void countsSocketClosedTwiceOnce() throws Exception {
        Socket first = open();
        for (int i = 1; i < HttpSockets.MAX_SOCKETS; i++) {
            open();
        }
        assertThrows(IOException.class, this::open);

        first.close();
        first.close();
        Socket last = open();
        assertThrows(IOException.class, this::open);

        sockets.close();
        assertTrue(last.isClosed());
        assertThrows(IOException.class, this::open);
    }

    @Test
    void refusesExcessDataWithoutBlocking() throws Exception {
        Socket socket = open();
        socket.setTcpNoDelay(true);
        OutputStream out = socket.getOutputStream();
        for (int i = 0; i < HttpSockets.MAX_RECEIVED_BYTES; i++) {
            out.write(0);
        }

        assertThrows(IOException.class, () -> out.write(0));
    }

    private Socket open() throws IOException {
        return sockets.createSocket(http.getInetAddress().getHostAddress(), http.getLocalPort());
    }
}
