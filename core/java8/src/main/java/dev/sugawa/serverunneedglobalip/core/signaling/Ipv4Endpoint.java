package dev.sugawa.serverunneedglobalip.core.signaling;

import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.UnknownHostException;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Conversion to and from the {@code <IPv4>:<port>} format. Never resolves names. */
public final class Ipv4Endpoint {
    /** Four octets and a port. */
    private static final Pattern FORMAT =
            Pattern.compile("(\\d{1,3})\\.(\\d{1,3})\\.(\\d{1,3})\\.(\\d{1,3}):(\\d{1,5})");

    /** Number of octets in an IPv4 address. */
    private static final int OCTETS = 4;

    private Ipv4Endpoint() {}

    /** Formats the endpoint as a string. */
    public static String format(InetSocketAddress endpoint) {
        return endpoint.getAddress().getHostAddress() + ":" + endpoint.getPort();
    }

    /** Parses the string. Returns empty if the format is invalid. */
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

    /** Creates an address. */
    private static InetSocketAddress create(byte[] address, int port) {
        try {
            return new InetSocketAddress(InetAddress.getByAddress(address), port);
        } catch (UnknownHostException e) {
            throw new AssertionError(e);
        }
    }
}
