package dev.sugawa.serverunneedglobalip.minecraft.client;

import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/** サーバ一覧でHTTPモードのサーバと分かったホスト. 参加するときは, 通常の接続を試さずにこのModで接続する. */
public final class HttpModeServers {
    /** 最後の問い合わせでHTTPモードのサーバだったホスト. */
    private static final Set<String> HOSTS = ConcurrentHashMap.newKeySet();

    private HttpModeServers() {}

    /** HTTPモードのサーバと分かっているか. */
    public static boolean contains(String host) {
        return HOSTS.contains(normalize(host));
    }

    /** HTTPモードのサーバとして覚える. */
    static void remember(String host) {
        HOSTS.add(normalize(host));
    }

    /** 通常のサーバか, 問い合わせに答えなかったので忘れる. */
    static void forget(String host) {
        HOSTS.remove(normalize(host));
    }

    /** ホスト名は大文字小文字を区別しない. */
    private static String normalize(String host) {
        return host.toLowerCase(Locale.ROOT);
    }
}
