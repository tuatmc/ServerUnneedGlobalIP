package dev.sugawa.serverunneedglobalip.core.signaling.http;

import dev.sugawa.serverunneedglobalip.core.signaling.ResponseTimeoutException;
import dev.sugawa.serverunneedglobalip.core.signaling.ServerInfo;
import dev.sugawa.serverunneedglobalip.core.signaling.ServerInfoJson;
import dev.sugawa.serverunneedglobalip.core.signaling.ServerInfoNotFoundException;
import dev.sugawa.serverunneedglobalip.core.signaling.SignalingException;
import dev.sugawa.serverunneedglobalip.core.signaling.SignalingLimitException;
import java.io.Closeable;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpRequest.BodyPublishers;
import java.time.Duration;
import java.util.Optional;

/** Client side of the HTTP signaling. */
public final class HttpClientSignaling implements Closeable {
    /** Time to wait for the serverinfo response. */
    private static final Duration FETCH_TIMEOUT = Duration.ofSeconds(10);

    /** Transport. */
    private final HttpTransport transport;

    /** Server URL. Ends with a slash. */
    private final URI baseUri;

    /** Connection ID added to every request. */
    private final Optional<String> connectionId;

    /** {@code baseUri} has the form {@code https://<host name>/}. */
    public HttpClientSignaling(HttpClient http, URI baseUri, Optional<String> connectionId) {
        this.transport = new HttpTransport(http);
        this.baseUri = baseUri;
        this.connectionId = connectionId;
    }

    /** Fetches the server info with {@code GET /serverinfo}. */
    public ServerInfo fetchServerInfo() throws SignalingException {
        HttpTransport.Reply reply =
                transport.send(request(ServerInfoHandler.PATH).GET().build(), FETCH_TIMEOUT);
        return switch (reply.status()) {
            case HttpReplies.OK -> ServerInfoJson.decode(reply.body());
            case HttpReplies.NOT_FOUND ->
                    throw new ServerInfoNotFoundException(
                            "Could not find the server information (HTTP 404)");
            default -> throw unexpected(reply);
        };
    }

    /**
     * Sends the address of this client with {@code POST /connect} and receives the server address.
     */
    public InetSocketAddress request(InetSocketAddress self, Duration timeout)
            throws SignalingException {
        String body = ConnectJson.write(ConnectJson.CLIENT, self);
        HttpRequest request =
                request(ConnectHandler.PATH)
                        .header("Content-Type", "application/json")
                        .POST(BodyPublishers.ofString(body))
                        .build();
        HttpTransport.Reply reply = transport.send(request, timeout);
        return switch (reply.status()) {
            case HttpReplies.OK ->
                    ConnectJson.read(ConnectJson.SERVER, reply.body())
                            .orElseThrow(() ->
                                    new SignalingException("Could not read the server address"));
            case HttpReplies.TOO_MANY_REQUESTS ->
                    throw new SignalingLimitException(
                            "Reached the connection request limit of the server");
            case HttpReplies.SERVICE_UNAVAILABLE ->
                    throw new ResponseTimeoutException("The server could not return its address");
            default -> throw unexpected(reply);
        };
    }

    /** Aborts running exchanges. */
    @Override
    public void close() {
        transport.close();
    }

    /**
     * Starts building a request. Uses HTTP/1.1 so that broken connections are not reused. The ID is
     * added afterwards so that it does not appear in the exception message for an unusable URL.
     */
    private HttpRequest.Builder request(String path) {
        String target = ConnectionIdQuery.appendTo(path.substring(1), connectionId);
        return HttpRequest.newBuilder(baseUri)
                .uri(baseUri.resolve(target))
                .version(HttpClient.Version.HTTP_1_1)
                .header("Accept", "application/json");
    }

    /** Creates the exception for an unexpected status. */
    private static SignalingException unexpected(HttpTransport.Reply reply) {
        return new SignalingException("The server returned an error: HTTP " + reply.status());
    }
}
