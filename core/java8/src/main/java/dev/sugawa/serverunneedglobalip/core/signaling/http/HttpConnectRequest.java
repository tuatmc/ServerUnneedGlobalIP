package dev.sugawa.serverunneedglobalip.core.signaling.http;

import dev.sugawa.serverunneedglobalip.core.signaling.SignalingException;
import java.net.InetSocketAddress;
import java.time.Duration;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * Connect request received by {@code POST /connect}. Only the first outcome decided is used for the
 * waiting HTTP response.
 */
public final class HttpConnectRequest {
    /** Address reported by the client itself. */
    private final InetSocketAddress client;

    /** Outcome. */
    private final CompletableFuture<Outcome> outcome = new CompletableFuture<>();

    HttpConnectRequest(InetSocketAddress client) {
        this.client = client;
    }

    /** Returns the global address reported by the client itself. */
    public InetSocketAddress client() {
        return client;
    }

    /**
     * Replies with the address through the waiting HTTP response. Fails if the deadline has passed.
     */
    public void respond(InetSocketAddress server) throws SignalingException {
        if (!outcome.complete(new Responded(server))) {
            throw new SignalingException(
                    "Could not reply because the HTTP response deadline has passed");
        }
    }

    /**
     * Replies with a refusal because the server is busy, the request is a duplicate, or the address
     * is unreachable.
     */
    public void refuse() {
        outcome.complete(new Refused());
    }

    /** Replies with a failure. Does nothing after a reply. */
    public void fail() {
        outcome.complete(new Failed());
    }

    /** Waits up to {@code timeout} until the outcome is decided. */
    Outcome await(Duration timeout) {
        try {
            return outcome.get(timeout.toNanos(), TimeUnit.NANOSECONDS);
        } catch (TimeoutException | ExecutionException e) {
            fail();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            fail();
        }
        return outcome.join();
    }

    /** Outcome of the request, as the HTTP response to send. */
    abstract static class Outcome {
        private Outcome() {}

        /** Returns the status code. */
        abstract int status();

        /** Returns the JSON body. */
        abstract String body();
    }

    /** Server address to return. */
    private static final class Responded extends Outcome {
        /** Address. */
        private final InetSocketAddress server;

        Responded(InetSocketAddress server) {
            this.server = server;
        }

        @Override
        int status() {
            return HttpReplies.OK;
        }

        @Override
        String body() {
            return ConnectJson.write(ConnectJson.SERVER, server);
        }
    }

    /**
     * Refusal because the server is busy, the request is a duplicate, or the address is
     * unreachable.
     */
    private static final class Refused extends Outcome {
        @Override
        int status() {
            return HttpReplies.TOO_MANY_REQUESTS;
        }

        @Override
        String body() {
            return HttpReplies.errorBody("server busy");
        }
    }

    /** Failure before a reply, or a passed deadline. */
    private static final class Failed extends Outcome {
        @Override
        int status() {
            return HttpReplies.SERVICE_UNAVAILABLE;
        }

        @Override
        String body() {
            return HttpReplies.errorBody("server could not respond");
        }
    }
}
