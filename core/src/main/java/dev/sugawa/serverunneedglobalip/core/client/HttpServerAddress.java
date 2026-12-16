package dev.sugawa.serverunneedglobalip.core.client;

import java.util.Locale;
import java.util.regex.Pattern;

/** HTTPモードのサーバのアドレス. トンネルが公開するホスト名で, httpsの443番ポートに問い合わせる. */
final class HttpServerAddress {
    /** 英数字とハイフンのラベルを2つ以上ドットでつないだホスト名. 最後のドットは有っても無くてもよい. */
    private static final Pattern HOST_NAME =
            Pattern.compile(
                    "[A-Za-z0-9](?:[A-Za-z0-9-]{0,61}[A-Za-z0-9])?"
                            + "(?:\\.[A-Za-z0-9](?:[A-Za-z0-9-]{0,61}[A-Za-z0-9])?)+\\.?");

    /** IPv4アドレスに見えるもの. */
    private static final Pattern NUMERIC = Pattern.compile("[0-9.]+");

    /** ホスト名の最大の長さ. */
    private static final int MAX_LENGTH = 253;

    private HttpServerAddress() {}

    /** ポートの無いホスト名で, IPアドレスでなければtrue. */
    static boolean isCandidate(String address) {
        return address.length() <= MAX_LENGTH
                && HOST_NAME.matcher(address).matches()
                && !NUMERIC.matcher(address).matches();
    }

    /** 確かめたホスト名を, 最後のドットを除き, 小文字にして返す. */
    static String host(String host) {
        if (!isCandidate(host)) {
            throw new IllegalArgumentException("Not an HTTP mode server host name: " + host);
        }
        String name = host.endsWith(".") ? host.substring(0, host.length() - 1) : host;
        return name.toLowerCase(Locale.ROOT);
    }
}
