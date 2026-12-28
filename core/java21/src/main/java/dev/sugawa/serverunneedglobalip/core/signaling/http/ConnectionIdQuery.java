package dev.sugawa.serverunneedglobalip.core.signaling.http;

import java.net.URI;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * The {@code _id=<ID>} in the URL query that carries the connection ID. It has the same form as the
 * one Minecraft adds to the host name of a connection, and is read the same way.
 */
final class ConnectionIdQuery {
    /** Key of the ID. */
    private static final String KEY = "_id";

    private ConnectionIdQuery() {}

    /** Appends the ID to the path if there is one. */
    static String appendTo(String path, Optional<String> connectionId) {
        return connectionId
                .map(id -> path + "?" + KEY + "=" + URLEncoder.encode(id, StandardCharsets.UTF_8))
                .orElse(path);
    }

    /** Extracts the ID. If there are several, uses the last one, as Minecraft does. */
    static Optional<String> read(URI uri) {
        return Stream.ofNullable(uri.getRawQuery())
                .flatMap(query -> Stream.of(query.split("&")))
                .map(parameter -> parameter.split("=", 2))
                .filter(parameter -> decode(parameter[0]).equals(KEY))
                .reduce((first, last) -> last)
                .map(parameter -> parameter.length == 1 ? "" : decode(parameter[1]));
    }

    /** Decodes a key or a value. */
    private static String decode(String encoded) {
        return URLDecoder.decode(encoded, StandardCharsets.UTF_8);
    }
}
