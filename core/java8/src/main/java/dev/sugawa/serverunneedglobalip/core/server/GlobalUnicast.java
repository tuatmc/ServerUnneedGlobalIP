package dev.sugawa.serverunneedglobalip.core.server;

import java.net.Inet4Address;
import java.net.InetSocketAddress;
import java.nio.ByteBuffer;
import java.util.List;

/**
 * Check for IPv4 addresses that STUN can return and that are reachable from the internet. The
 * special-purpose ranges follow the IANA list.
 */
final class GlobalUnicast {
    /** Ranges that are not reachable from the internet. */
    private static final List<Block> NOT_GLOBAL =
            List.of(
                    Block.of(0, 0, 0, 0, 8),
                    Block.of(10, 0, 0, 0, 8),
                    Block.of(100, 64, 0, 0, 10),
                    Block.of(127, 0, 0, 0, 8),
                    Block.of(169, 254, 0, 0, 16),
                    Block.of(172, 16, 0, 0, 12),
                    Block.of(192, 0, 0, 0, 24),
                    Block.of(192, 0, 2, 0, 24),
                    Block.of(192, 88, 99, 0, 24),
                    Block.of(192, 168, 0, 0, 16),
                    Block.of(198, 18, 0, 0, 15),
                    Block.of(198, 51, 100, 0, 24),
                    Block.of(203, 0, 113, 0, 24),
                    Block.of(224, 0, 0, 0, 4),
                    Block.of(240, 0, 0, 0, 4));

    private GlobalUnicast() {}

    /** Returns whether the address is global unicast IPv4. */
    static boolean contains(InetSocketAddress endpoint) {
        return endpoint.getAddress() instanceof Inet4Address address
                && NOT_GLOBAL.stream().noneMatch(block -> block.contains(toInt(address)));
    }

    /** Converts the address to a 32-bit integer. */
    private static int toInt(Inet4Address address) {
        return ByteBuffer.wrap(address.getAddress()).getInt();
    }

    /**
     * Range of addresses.
     *
     * @param network start of the range
     * @param mask mask of the network part
     */
    private record Block(int network, int mask) {
        /** Returns the range of {@code a.b.c.d/prefixLength}. */
        static Block of(int a, int b, int c, int d, int prefixLength) {
            return new Block(a << 24 | b << 16 | c << 8 | d, -1 << (Integer.SIZE - prefixLength));
        }

        /** Returns whether the address is in the range. */
        boolean contains(int address) {
            return (address & mask) == network;
        }
    }
}
