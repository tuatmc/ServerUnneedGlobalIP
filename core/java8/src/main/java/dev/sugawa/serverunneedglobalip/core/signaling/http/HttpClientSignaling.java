package dev.sugawa.serverunneedglobalip.core.signaling.http;

import dev.sugawa.serverunneedglobalip.core.signaling.ResponseTimeoutException;
import dev.sugawa.serverunneedglobalip.core.signaling.ServerInfo;
import dev.sugawa.serverunneedglobalip.core.signaling.ServerInfoJson;
import dev.sugawa.serverunneedglobalip.core.signaling.ServerInfoNotFoundException;
import dev.sugawa.serverunneedglobalip.core.signaling.SignalingException;
import dev.sugawa.serverunneedglobalip.core.signaling.SignalingLimitException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.time.Duration;
import java.util.Optional;

/** Client side of the HTTP signaling. */
public final class HttpClientSignaling {
    /** Time to wait for the serverinfo response. */
    private static final Duration FETCH_TIMEOUT = Duration.ofSeconds(10);

    /** Transport. */
    private final HttpTransport transport;

    /** Server URL. Ends with a slash. */
    private final URI baseUri;

    /** Connection ID added to every request. */
    private final Optional<String> connectionId;

    /** {@code baseUri} has the form {@code https://<host name>/}. */
    public HttpClientSignaling(
            HttpTransport transport, URI baseUri, Optional<String> connectionId) {
        this.transport = transport;
        this.baseUri = baseUri;
        this.connectionId = connectionId;
    }

    /** Fetches the server info with {@code GET /serverinfo}. */
    public ServerInfo fetchServerInfo() throws SignalingException {
        HttpTransport.Reply reply =
                transport.send(ClientRequest.get(uri(ServerInfoHandler.PATH)), FETCH_TIMEOUT);
        switch (reply.status()) {
            case HttpReplies.OK:
                return ServerInfoJson.decode(reply.body());
            case HttpReplies.NOT_FOUND:
                throw new ServerInfoNotFoundException(
                        "Could not find the server information (HTTP 404)");
            default:
                throw unexpected(reply);
        }
    }

    /**
     * Sends the address of this client with {@code POST /connect} and receives the server address.
     */
    public InetSocketAddress request(InetSocketAddress self, Duration timeout)
            throws SignalingException {
        String body = ConnectJson.write(ConnectJson.CLIENT, self);
        HttpTransport.Reply reply =
                transport.send(ClientRequest.post(uri(ConnectHandler.PATH), body), timeout);
        switch (reply.status()) {
            case HttpReplies.OK:
                return ConnectJson.read(ConnectJson.SERVER, reply.body())
                        .orElseThrow(
                                () -> new SignalingException("Could not read the server address"));
            case HttpReplies.TOO_MANY_REQUESTS:
                throw new SignalingLimitException(
                        "Reached the connection request limit of the server");
            case HttpReplies.SERVICE_UNAVAILABLE:
                throw new ResponseTimeoutException("The server could not return its address");
            default:
                throw unexpected(reply);
        }
    }

    /** Returns the URL to send a request to, with the ID. */
    private URI uri(String path) {
        return baseUri.resolve(ConnectionIdQuery.appendTo(path.substring(1), connectionId));
    }

    /** Creates the exception for an unexpected status. */
    private static SignalingException unexpected(HttpTransport.Reply reply) {
        return new SignalingException("The server returned an error: HTTP " + reply.status());
    }
}
