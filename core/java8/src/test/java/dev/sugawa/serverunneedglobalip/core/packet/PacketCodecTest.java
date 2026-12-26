package dev.sugawa.serverunneedglobalip.core.packet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import dev.sugawa.serverunneedglobalip.core.TestData;
import java.nio.ByteBuffer;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

class PacketCodecTest {
    private static ByteBuffer bytes(String hex) {
        return ByteBuffer.wrap(TestData.fromHex(hex));
    }

    private static Packet.Data data(int seq, int ack, boolean gap, String hex) {
        return new Packet.Data(seq, ack, gap, bytes(hex));
    }

    static Stream<Arguments> specVectors() {
        return Stream.of(
                Arguments.of(new Packet.Hello(), "abcd0000"),
                Arguments.of(data(1, 2, false, "aabb"), "abcd00010000000100000002aabb"),
                Arguments.of(data(-2, -3, true, "ff"), "abcd0201fffffffefffffffdff"),
                Arguments.of(new Packet.Ack(0x01020304, false), "abcd000201020304"),
                Arguments.of(new Packet.Ack(-1, true), "abcd0202ffffffff"),
                Arguments.of(new Packet.Fin(0x7fffffff), "abcd00037fffffff"));
    }

    @ParameterizedTest
    @MethodSource("specVectors")
    void encodesToSpecBytesAndDecodesBack(Packet packet, String hex) throws Exception {
        assertEquals(bytes(hex), PacketCodec.encode(packet));
        assertEquals(bytes(hex), PacketCodec.encode(PacketCodec.decode(bytes(hex))));
    }

    @ParameterizedTest
    @CsvSource({
        "abcd0301fffffffefffffffdff, abcd0201fffffffefffffffdff",
        "abcd0101000000000000000001, abcd0001000000000000000001",
    })
    void readsProbeAsNormalData(String probe, String data) throws Exception {
        assertEquals(bytes(data), PacketCodec.encode(PacketCodec.decode(bytes(probe))));
    }

    @Test
    void keepsCallerBuffersUntouched() throws Exception {
        ByteBuffer payload = bytes("0102030405");
        payload.position(2);
        PacketCodec.encode(new Packet.Data(0, 0, false, payload));
        assertEquals(2, payload.position());

        ByteBuffer input = bytes("00abcd000300000005");
        input.position(1);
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
                "abcd0401000000010000000201",
                "abcd000000",
                "abcd0200",
                "abcd00020000000000",
                "abcd0001000000010000",
                "abcd00010000000100000002",
                "abcd0302ffffffff",
                "abcd0103ffffffff",
                "abcd0203ffffffff",
                "abcd0003",
                "abcd0003000000",
                "abcd000300000005aa"
            })
    void rejectsInvalidPackets(String hex) {
        assertThrows(InvalidPacketException.class, () -> PacketCodec.decode(bytes(hex)));
    }
}
