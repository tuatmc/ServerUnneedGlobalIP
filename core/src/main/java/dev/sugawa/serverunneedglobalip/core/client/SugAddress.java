package dev.sugawa.serverunneedglobalip.core.client;

import dev.sugawa.serverunneedglobalip.core.SugException;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** {@code <TOPIC>.sug}形式のアドレス. 末尾はホスト名と同じく, 大文字小文字と最後のドットの有無を区別しない. */
final class SugAddress {
    /** 末尾が.sugのアドレス. */
    private static final Pattern FORMAT =
            Pattern.compile("(.+)\\.sug\\.?", Pattern.CASE_INSENSITIVE);

    /** トピックに使える文字と長さ. */
    private static final Pattern TOPIC = Pattern.compile("[A-Za-z0-9_-]{1,43}");

    private SugAddress() {}

    /** 末尾が.sugか. */
    static boolean matches(String host) {
        return FORMAT.matcher(host).matches();
    }

    /** トピックを取り出す. トピックは大文字小文字を区別するので, そのまま返す. */
    static String topic(String host) throws SugException {
        Matcher matcher = FORMAT.matcher(host);
        if (!matcher.matches() || !TOPIC.matcher(matcher.group(1)).matches()) {
            throw new SugException("<TOPIC>.sugの形式ではありません: " + host);
        }
        return matcher.group(1);
    }
}
