package dev.sugawa.serverunneedglobalip.core.signaling;

import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.UnknownHostException;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** {@code <IPv4>:<port>}形式の変換. 名前解決はしない. */
public final class Ipv4Endpoint {
    /** 4つのオクテットとポート. */
    private static final Pattern FORMAT =
            Pattern.compile("(\\d{1,3})\\.(\\d{1,3})\\.(\\d{1,3})\\.(\\d{1,3}):(\\d{1,5})");

    /** IPv4のオクテット数. */
    private static final int OCTETS = 4;

    private Ipv4Endpoint() {}

    /** 文字列にする. */
    public static String format(InetSocketAddress endpoint) {
        return endpoint.getAddress().getHostAddress() + ":" + endpoint.getPort();
    }

    /** 文字列を読む. 正しい形式でなければ空. */
    public static Optional<InetSocketAddress> parse(String text) {
        Matcher matcher = FORMAT.matcher(text);
        if (!matcher.matches()) {
            return Optional.empty();
        }
        byte[] address = new byte[OCTETS];
        for (int i = 0; i < OCTETS; i++) {
            int octet = Integer.parseInt(matcher.group(i + 1));
            if (octet > 0xff) {
                return Optional.empty();
            }
            address[i] = (byte) octet;
        }
        int port = Integer.parseInt(matcher.group(OCTETS + 1));
        return port >= 1 && port <= 0xffff ? Optional.of(create(address, port)) : Optional.empty();
    }

    /** アドレスを作る. */
    private static InetSocketAddress create(byte[] address, int port) {
        try {
            return new InetSocketAddress(InetAddress.getByAddress(address), port);
        } catch (UnknownHostException e) {
            throw new AssertionError(e);
        }
    }
}
