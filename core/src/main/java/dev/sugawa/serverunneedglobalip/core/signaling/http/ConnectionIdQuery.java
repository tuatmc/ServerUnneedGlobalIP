package dev.sugawa.serverunneedglobalip.core.signaling.http;

import java.net.URI;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Optional;
import java.util.stream.Stream;

/** 接続のIDを運ぶ, URLのクエリの{@code _id=<ID>}. Minecraftが接続のホスト名に付けるものと同じ形で, 同じように読む. */
final class ConnectionIdQuery {
    /** IDのキー. */
    private static final String KEY = "_id";

    private ConnectionIdQuery() {}

    /** IDがあればパスに付ける. */
    static String appendTo(String path, Optional<String> connectionId) {
        return connectionId
                .map(id -> path + "?" + KEY + "=" + URLEncoder.encode(id, StandardCharsets.UTF_8))
                .orElse(path);
    }

    /** IDを取り出す. 複数あれば, Minecraftと同じく最後のものを使う. */
    static Optional<String> read(URI uri) {
        return Stream.ofNullable(uri.getRawQuery())
                .flatMap(query -> Stream.of(query.split("&")))
                .map(parameter -> parameter.split("=", 2))
                .filter(parameter -> decode(parameter[0]).equals(KEY))
                .reduce((first, last) -> last)
                .map(parameter -> parameter.length == 1 ? "" : decode(parameter[1]));
    }

    /** キーか値をデコードする. */
    private static String decode(String encoded) {
        return URLDecoder.decode(encoded, StandardCharsets.UTF_8);
    }
}
