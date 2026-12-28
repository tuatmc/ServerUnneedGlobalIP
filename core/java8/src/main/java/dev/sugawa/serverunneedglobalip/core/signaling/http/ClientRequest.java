package dev.sugawa.serverunneedglobalip.core.signaling.http;

import java.net.URI;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.Optional;

/** Request sent by the client. */
final class ClientRequest {
    /** Method. */
    private final String method;

    /** URL. Has a host. */
    private final URI uri;

    /** JSON to send, or empty if there is no body. */
    private final Optional<String> json;

    /** The message for an unusable URL leaves out the query, which can have the connection ID. */
    private ClientRequest(String method, URI uri, Optional<String> json) {
        if (uri.getHost() == null) {
            throw new IllegalArgumentException("Unsupported URL: " + uri.resolve("/"));
        }
        this.method = method;
        this.uri = uri;
        this.json = json;
    }

    /** Creates a GET request. */
    static ClientRequest get(URI uri) {
        return new ClientRequest("GET", uri, Optional.empty());
    }

    /** Creates a POST request. */
    static ClientRequest post(URI uri, String json) {
        return new ClientRequest("POST", uri, Optional.of(json));
    }

    /** Returns the URL. */
    URI uri() {
        return uri;
    }

    /** Returns the bytes to send. */
    byte[] encode() {
        byte[] body = json.orElse("").getBytes(StandardCharsets.UTF_8);
        byte[] head = head(body.length).getBytes(StandardCharsets.US_ASCII);
        return ByteBuffer.allocate(head.length + body.length).put(head).put(body).array();
    }

    /** Returns the request line and the headers. */
    private String head(int bodyBytes) {
        String type = json.isPresent() ? "Content-Type: application/json\r\n" : "";
        return method
                + " "
                + target()
                + " HTTP/1.1\r\n"
                + "Host: "
                + host()
                + "\r\n"
                + "User-Agent: ServerUnneedGlobalIP\r\n"
                + "Accept: application/json\r\n"
                + type
                + "Content-Length: "
                + bodyBytes
                + "\r\n"
                + "Connection: close\r\n"
                + "\r\n";
    }

    /** Returns the path and the query. */
    private String target() {
        String query = uri.getRawQuery() == null ? "" : "?" + uri.getRawQuery();
        return uri.getRawPath() + query;
    }

    /** Returns the host, with the port only if the URL has one. */
    private String host() {
        return uri.getPort() == -1 ? uri.getHost() : uri.getHost() + ":" + uri.getPort();
    }
}
