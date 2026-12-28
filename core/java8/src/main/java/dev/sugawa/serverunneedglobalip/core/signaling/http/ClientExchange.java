package dev.sugawa.serverunneedglobalip.core.signaling.http;

import dev.sugawa.serverunneedglobalip.core.DaemonThreads;
import java.io.Closeable;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.Proxy;
import java.net.ProxySelector;
import java.net.Socket;
import java.net.URI;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLParameters;
import javax.net.ssl.SSLSocket;

/**
 * One request and its response, on a connection and a thread of their own. Closing the socket ends
 * every blocking operation except the name lookup and the request to a proxy, so the caller waits
 * for the result instead of the thread.
 */
final class ClientExchange implements Closeable {
    /** Request to send. */
    private final ClientRequest request;

    /** Time limit of the exchange. */
    private final Duration timeout;

    /** Proxy to connect through. */
    private final Proxy proxy;

    /** Connection without TLS. Only this one is closed, because closing TLS can block. */
    private final Socket socket;

    /** Result. */
    private final FutureTask<HttpTransport.Reply> result = new FutureTask<>(this::exchange);

    ClientExchange(ClientRequest request, Duration timeout) {
        this.request = request;
        this.timeout = timeout;
        this.proxy = proxyFor(request.uri());
        this.socket = new Socket(proxy);
    }

    /** Selects an HTTP proxy from the settings of the JVM. Other types are not used. */
    private static Proxy proxyFor(URI uri) {
        ProxySelector selector = ProxySelector.getDefault();
        List<Proxy> proxies = selector == null ? null : selector.select(uri);
        return proxies == null || proxies.isEmpty() || proxies.get(0).type() != Proxy.Type.HTTP
                ? Proxy.NO_PROXY
                : proxies.get(0);
    }

    /** Runs the exchange on another thread and waits until it ends or the time limit passes. */
    HttpTransport.Reply run() throws InterruptedException, ExecutionException, TimeoutException {
        DaemonThreads.start("sug-client-http", result);
        return result.get(timeout.toNanos(), TimeUnit.NANOSECONDS);
    }

    /** Aborts the exchange. Can be called from any thread and does not block. */
    @Override
    public void close() {
        result.cancel(true);
        closeSocket();
    }

    /** Closes the connection, ignoring failures. */
    private void closeSocket() {
        try {
            socket.close();
        } catch (IOException e) {
            // Nothing can be done about a failure while closing
        }
    }

    /** Sends the request and reads the response. */
    private HttpTransport.Reply exchange() throws IOException {
        try {
            Socket connection = connect();
            connection.getOutputStream().write(request.encode());
            return new ResponseReader(connection.getInputStream()).read();
        } finally {
            closeSocket();
        }
    }

    /** Connects and returns the socket to use for the request. */
    private Socket connect() throws IOException {
        URI uri = request.uri();
        boolean secure = uri.getScheme().equalsIgnoreCase("https");
        int port = uri.getPort() == -1 ? (secure ? 443 : 80) : uri.getPort();
        int limitMillis = limitMillis();
        socket.setSoTimeout(limitMillis);
        socket.connect(destination(uri.getHost(), port), limitMillis);
        return secure ? startTls(uri.getHost(), port) : socket;
    }

    /**
     * Returns the time limit for the operations of the socket. It ends the thread when closing the
     * socket cannot.
     */
    private int limitMillis() {
        return (int) Math.max(1, Math.min(timeout.toMillis(), Integer.MAX_VALUE));
    }

    /** Returns the address to connect to. A proxy resolves the name itself. */
    private InetSocketAddress destination(String host, int port) {
        return proxy == Proxy.NO_PROXY
                ? new InetSocketAddress(host, port)
                : InetSocketAddress.createUnresolved(host, port);
    }

    /** Starts TLS. Also checks that the certificate is for the host, which is not the default. */
    private Socket startTls(String host, int port) throws IOException {
        SSLSocket secure =
                (SSLSocket) tlsContext().getSocketFactory().createSocket(socket, host, port, true);
        SSLParameters parameters = secure.getSSLParameters();
        parameters.setEndpointIdentificationAlgorithm("HTTPS");
        secure.setSSLParameters(parameters);
        secure.startHandshake();
        return secure;
    }

    /** Returns the TLS settings of the JVM. */
    private static SSLContext tlsContext() throws IOException {
        try {
            return SSLContext.getDefault();
        } catch (NoSuchAlgorithmException e) {
            throw new IOException("TLS is not available", e);
        }
    }
}
