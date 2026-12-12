package dev.sugawa.serverunneedglobalip.core.packet;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.nio.ByteBuffer;
import java.util.HexFormat;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

class PacketCodecTest {
    private static ByteBuffer bytes(String hex) {
        return ByteBuffer.wrap(HexFormat.of().parseHex(hex));
    }

    private static Packet.Data data(int seq, int ack, boolean probe, boolean gap, String hex) {
        return new Packet.Data(seq, ack, probe, gap, bytes(hex));
    }

    static Stream<Arguments> specVectors() {
        return Stream.of(
                Arguments.of(new Packet.Hello(), "abcd0000"),
                Arguments.of(data(1, 2, false, false, "aabb"), "abcd0001000000010000000" + "2aabb"),
                Arguments.of(data(-2, -3, true, true, "ff"), "abcd0301fffffffefffffffdff"),
                Arguments.of(data(0, 0, true, false, "01"), "abcd0101000000000000000001"),
                Arguments.of(new Packet.Ack(0x01020304, false), "abcd000201020304"),
                Arguments.of(new Packet.Ack(-1, true), "abcd0202ffffffff"),
                Arguments.of(new Packet.Fin(0x7fffffff), "abcd00037fffffff"));
    }

    @ParameterizedTest
    @MethodSource("specVectors")
    void encodesToSpecBytesAndDecodesBack(Packet packet, String hex) throws Exception {
        ByteBuffer encoded = PacketCodec.encode(packet);
        assertArrayEquals(HexFormat.of().parseHex(hex), toArray(encoded));
        assertEquals(packet, PacketCodec.decode(bytes(hex)));
    }

    @Test
    void keepsCallerBuffersUntouched() throws Exception {
        ByteBuffer payload = bytes("0102030405");
        payload.position(2);
        PacketCodec.encode(new Packet.Data(0, 0, false, false, payload));
        assertEquals(2, payload.position());

        ByteBuffer input = bytes("00abcd000300000005").position(1);
        PacketCodec.decode(input);
        assertEquals(1, input.position());
        assertEquals(9, input.limit());
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "",
                "abcd00",
                "abce0000",
                "abcd0004",
                "abcd0400",
                "abcd800000",
                "abcd000000",
                "abcd0200",
                "abcd00020000000000",
                "abcd0001000000010000",
                "abcd00010000000100000002",
                "abcd0302ffffffff",
                "abcd0202ffffffff00",
                "abcd0103ffffffff",
                "abcd0203ffffffff",
                "abcd0003",
                "abcd0003000000",
                "abcd000300000005aa"
            })
    void rejectsInvalidPackets(String hex) {
        assertThrows(InvalidPacketException.class, () -> PacketCodec.decode(bytes(hex)));
    }

    private static byte[] toArray(ByteBuffer buffer) {
        byte[] array = new byte[buffer.remaining()];
        buffer.get(array);
        return array;
    }
}
