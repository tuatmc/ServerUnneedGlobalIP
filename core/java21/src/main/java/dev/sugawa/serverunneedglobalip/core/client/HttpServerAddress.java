package dev.sugawa.serverunneedglobalip.core.client;

import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Address of a server exposed over https. It is the host name that the tunnel exposes, and requests
 * go to its https port 443.
 */
final class HttpServerAddress {
    /**
     * Host name of two or more labels of letters, digits and hyphens, joined by dots. The trailing
     * dot is optional.
     */
    private static final Pattern HOST_NAME =
            Pattern.compile(
                    "[A-Za-z0-9](?:[A-Za-z0-9-]{0,61}[A-Za-z0-9])?"
                            + "(?:\\.[A-Za-z0-9](?:[A-Za-z0-9-]{0,61}[A-Za-z0-9])?)+\\.?");

    /** Anything that looks like an IPv4 address. */
    private static final Pattern NUMERIC = Pattern.compile("[0-9.]+");

    /** Maximum length of a host name. */
    private static final int MAX_LENGTH = 253;

    private HttpServerAddress() {}

    /** Returns true for a host name that has no port and is not an IP address. */
    static boolean isCandidate(String address) {
        return address.length() <= MAX_LENGTH
                && HOST_NAME.matcher(address).matches()
                && !NUMERIC.matcher(address).matches();
    }

    /** Checks the host name and returns it in lower case without the trailing dot. */
    static String host(String host) {
        if (!isCandidate(host)) {
            throw new IllegalArgumentException(
                    "Not a ServerUnneedGlobalIP server host name: " + host);
        }
        String name = host.endsWith(".") ? host.substring(0, host.length() - 1) : host;
        return name.toLowerCase(Locale.ROOT);
    }
}
