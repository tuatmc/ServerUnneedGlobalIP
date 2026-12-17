package dev.sugawa.serverunneedglobalip.core.signaling.http;

import java.net.URI;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Optional;
import java.util.stream.Stream;

/** 接続のIDを運ぶ, URLのクエリの{@code _id_<ID>}. IDのエンコードは, Minecraftが接続のホスト名に付けるときと同じ. */
final class ConnectionIdQuery {
    /** IDの前に付ける文字. */
    private static final String PREFIX = "_id_";

    private ConnectionIdQuery() {}

    /** IDがあればパスに付ける. */
    static String appendTo(String path, Optional<String> connectionId) {
        return connectionId
                .map(id -> path + "?" + PREFIX + URLEncoder.encode(id, StandardCharsets.UTF_8))
                .orElse(path);
    }

    /** IDを取り出す. 複数あれば, Minecraftと同じく最後のものを使う. */
    static Optional<String> read(URI uri) {
        return Stream.ofNullable(uri.getRawQuery())
                .flatMap(query -> Stream.of(query.split("&")))
                .map(parameter -> URLDecoder.decode(parameter, StandardCharsets.UTF_8))
                .filter(parameter -> parameter.startsWith(PREFIX))
                .reduce((first, last) -> last)
                .map(parameter -> parameter.substring(PREFIX.length()));
    }
}
