package dev.sugawa.serverunneedglobalip.core.signaling.http;

import java.io.UnsupportedEncodingException;
import java.net.URI;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * The {@code _id=<ID>} in the URL query that carries the connection ID. It has the same form as the
 * one Minecraft adds to the host name of a connection, and is read the same way.
 */
final class ConnectionIdQuery {
    /** Character encoding of the ID. Java 8 takes only its name. */
    private static final String UTF_8 = "UTF-8";

    /** Key of the ID. */
    private static final String KEY = "_id";

    private ConnectionIdQuery() {}

    /** Appends the ID to the path if there is one. */
    static String appendTo(String path, Optional<String> connectionId) {
        return connectionId.map(id -> path + "?" + KEY + "=" + encode(id)).orElse(path);
    }

    /** Extracts the ID. If there are several, uses the last one, as Minecraft does. */
    static Optional<String> read(URI uri) {
        return Optional.ofNullable(uri.getRawQuery()).flatMap(ConnectionIdQuery::readLast);
    }

    /** Extracts the last ID in the query. */
    private static Optional<String> readLast(String query) {
        return Stream.of(query.split("&"))
                .map(parameter -> parameter.split("=", 2))
                .filter(parameter -> decode(parameter[0]).equals(KEY))
                .reduce((first, last) -> last)
                .map(parameter -> parameter.length == 1 ? "" : decode(parameter[1]));
    }

    /** Encodes the ID. */
    private static String encode(String id) {
        try {
            return URLEncoder.encode(id, UTF_8);
        } catch (UnsupportedEncodingException e) {
            throw new AssertionError(e);
        }
    }

    /** Decodes a key or a value. */
    private static String decode(String encoded) {
        try {
            return URLDecoder.decode(encoded, UTF_8);
        } catch (UnsupportedEncodingException e) {
            throw new AssertionError(e);
        }
    }
}
