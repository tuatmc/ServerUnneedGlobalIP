package dev.sugawa.serverunneedglobalip.core.server;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.net.InetSocketAddress;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

class GlobalUnicastTest {
    private static final List<String> NOT_GLOBAL =
            Arrays.asList(
                    "0.0.0.0:1",
                    "0.255.255.255:1",
                    "10.1.2.3:1",
                    "100.64.0.1:1",
                    "100.127.255.255:1",
                    "127.0.0.1:1",
                    "169.254.1.1:1",
                    "172.16.0.1:1",
                    "172.31.255.255:1",
                    "192.0.0.9:1",
                    "192.0.2.1:1",
                    "192.88.99.1:1",
                    "192.168.1.10:1",
                    "198.18.0.1:1",
                    "198.19.255.255:1",
                    "198.51.100.1:1",
                    "203.0.113.1:1",
                    "224.0.0.1:1",
                    "239.255.255.250:1",
                    "240.0.0.1:1",
                    "255.255.255.255:1",
                    "[2001:4860::8888]:1");
    private static final List<String> GLOBAL =
            Arrays.asList(
                    "1.0.0.1:1",
                    "8.8.8.8:65535",
                    "9.255.255.255:1",
                    "11.0.0.0:1",
                    "100.63.255.255:1",
                    "100.128.0.0:1",
                    "172.15.255.255:1",
                    "172.32.0.0:1",
                    "192.0.1.1:1",
                    "192.169.0.1:1",
                    "198.20.0.1:1",
                    "223.255.255.254:1");

    @Test
    void acceptsOnlyGlobalUnicastIpv4() {
        List<String> accepted =
                Stream.concat(NOT_GLOBAL.stream(), GLOBAL.stream())
                        .filter(GlobalUnicastTest::accepts)
                        .collect(Collectors.toList());
        assertEquals(GLOBAL, accepted);
    }

    private static boolean accepts(String endpoint) {
        int colon = endpoint.lastIndexOf(':');
        String host = endpoint.substring(0, colon).replace("[", "").replace("]", "");
        int port = Integer.parseInt(endpoint.substring(colon + 1));
        return GlobalUnicast.contains(new InetSocketAddress(host, port));
    }
}
