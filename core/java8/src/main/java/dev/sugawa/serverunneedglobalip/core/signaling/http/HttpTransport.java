package dev.sugawa.serverunneedglobalip.core.signaling.http;

import dev.sugawa.serverunneedglobalip.core.signaling.ResponseTimeoutException;
import dev.sugawa.serverunneedglobalip.core.signaling.SignalingException;
import java.io.Closeable;
import java.net.SocketTimeoutException;
import java.time.Duration;
import java.util.Set;
import java.util.concurrent.CancellationException;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeoutException;

/**
 * Transport that sends requests with limits on the body size and on the time including the body.
 * Does not follow redirects. Can be aborted from another thread.
 */
public final class HttpTransport implements Closeable {
    /**
     * Maximum size of a response body. Fits even a serverinfo with the largest status Minecraft can
     * return (32767 characters).
     */
    static final int MAX_BODY_BYTES = 128 * 1024;

    /** Exchanges that have not finished. */
    private final Set<ClientExchange> running = ConcurrentHashMap.newKeySet();

    /** Whether this is closed. */
    private volatile boolean closed;

    /**
     * Sends the request and waits until the response ends.
     *
     * @throws ResponseTimeoutException if the response does not end within {@code timeout}
     */
    Reply send(ClientRequest request, Duration timeout) throws SignalingException {
        ClientExchange exchange = new ClientExchange(request, timeout);
        running.add(exchange);
        if (closed) {
            exchange.close();
        }
        try {
            return exchange.run();
        } catch (TimeoutException e) {
            throw new ResponseTimeoutException("No response from the server");
        } catch (ExecutionException e) {
            throw failure(e.getCause());
        } catch (CancellationException e) {
            throw new SignalingException("Communication with the server was canceled", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new SignalingException("Communication with the server was interrupted", e);
        } finally {
            exchange.close();
            running.remove(exchange);
        }
    }

    /** Creates the exception for a failure. The socket has the same time limit as the exchange. */
    private static SignalingException failure(Throwable cause) {
        return isTimeout(cause)
                ? new ResponseTimeoutException("No response from the server")
                : new SignalingException("Could not communicate with the server: " + cause, cause);
    }

    /** Looks at the causes too, because Java 8 wraps the failure of a request to a proxy. */
    private static boolean isTimeout(Throwable failure) {
        return failure instanceof SocketTimeoutException
                || failure != null && isTimeout(failure.getCause());
    }

    /** Aborts running exchanges. */
    @Override
    public void close() {
        closed = true;
        running.forEach(ClientExchange::close);
    }

    /** Response. */
    static final class Reply {
        /** Status code. */
        private final int status;

        /** Body. */
        private final String body;

        Reply(int status, String body) {
            this.status = status;
            this.body = body;
        }

        /** Returns the status code. */
        int status() {
            return status;
        }

        /** Returns the body. */
        String body() {
            return body;
        }
    }
}
