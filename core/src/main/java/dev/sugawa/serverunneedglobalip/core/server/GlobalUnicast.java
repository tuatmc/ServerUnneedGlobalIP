package dev.sugawa.serverunneedglobalip.core.server;

import java.net.Inet4Address;
import java.net.InetSocketAddress;
import java.nio.ByteBuffer;
import java.util.List;

/** STUNが返しうる, インターネットから届くIPv4のアドレスか. 特殊用途の範囲はIANAの一覧による. */
final class GlobalUnicast {
    /** インターネットから届かない範囲. */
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

    /** グローバルなユニキャストのIPv4で, ポートが0でないか. */
    static boolean contains(InetSocketAddress endpoint) {
        return endpoint.getAddress() instanceof Inet4Address address
                && endpoint.getPort() != 0
                && NOT_GLOBAL.stream().noneMatch(block -> block.contains(toInt(address)));
    }

    /** アドレスを32ビットの整数にする. */
    private static int toInt(Inet4Address address) {
        return ByteBuffer.wrap(address.getAddress()).getInt();
    }

    /**
     * アドレスの範囲.
     *
     * @param network 範囲の先頭
     * @param mask ネットワーク部のマスク
     */
    private record Block(int network, int mask) {
        /** {@code a.b.c.d/prefixLength}の範囲. */
        static Block of(int a, int b, int c, int d, int prefixLength) {
            return new Block(a << 24 | b << 16 | c << 8 | d, -1 << (Integer.SIZE - prefixLength));
        }

        /** 範囲に入るか. */
        boolean contains(int address) {
            return (address & mask) == network;
        }
    }
}
