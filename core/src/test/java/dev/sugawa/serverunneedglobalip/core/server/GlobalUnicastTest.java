package dev.sugawa.serverunneedglobalip.core.server;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.net.InetSocketAddress;
import java.util.Map;
import java.util.TreeMap;
import org.junit.jupiter.api.Test;

class GlobalUnicastTest {
    @Test
    void acceptsOnlyGlobalUnicastIpv4WithPort() {
        Map<String, Boolean> table =
                Map.ofEntries(
                        Map.entry("0.0.0.0:1", false),
                        Map.entry("0.255.255.255:1", false),
                        Map.entry("10.1.2.3:1", false),
                        Map.entry("100.64.0.1:1", false),
                        Map.entry("100.127.255.255:1", false),
                        Map.entry("127.0.0.1:1", false),
                        Map.entry("169.254.1.1:1", false),
                        Map.entry("172.16.0.1:1", false),
                        Map.entry("172.31.255.255:1", false),
                        Map.entry("192.0.0.9:1", false),
                        Map.entry("192.0.2.1:1", false),
                        Map.entry("192.88.99.1:1", false),
                        Map.entry("192.168.1.10:1", false),
                        Map.entry("198.18.0.1:1", false),
                        Map.entry("198.19.255.255:1", false),
                        Map.entry("198.51.100.1:1", false),
                        Map.entry("203.0.113.1:1", false),
                        Map.entry("224.0.0.1:1", false),
                        Map.entry("239.255.255.250:1", false),
                        Map.entry("240.0.0.1:1", false),
                        Map.entry("255.255.255.255:1", false),
                        Map.entry("[2001:4860::8888]:1", false),
                        Map.entry("8.8.8.8:0", false),
                        Map.entry("1.0.0.1:1", true),
                        Map.entry("8.8.8.8:65535", true),
                        Map.entry("9.255.255.255:1", true),
                        Map.entry("11.0.0.0:1", true),
                        Map.entry("100.63.255.255:1", true),
                        Map.entry("100.128.0.0:1", true),
                        Map.entry("172.15.255.255:1", true),
                        Map.entry("172.32.0.0:1", true),
                        Map.entry("192.0.1.1:1", true),
                        Map.entry("192.169.0.1:1", true),
                        Map.entry("198.20.0.1:1", true),
                        Map.entry("223.255.255.254:1", true));
        Map<String, Boolean> actual = new TreeMap<>();
        table.keySet().forEach(endpoint -> actual.put(endpoint, accepts(endpoint)));
        assertEquals(new TreeMap<>(table), actual);
    }

    private static boolean accepts(String endpoint) {
        int colon = endpoint.lastIndexOf(':');
        String host = endpoint.substring(0, colon).replace("[", "").replace("]", "");
        int port = Integer.parseInt(endpoint.substring(colon + 1));
        return GlobalUnicast.contains(new InetSocketAddress(host, port));
    }
}
