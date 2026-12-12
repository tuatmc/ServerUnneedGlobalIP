package dev.sugawa.serverunneedglobalip.core.stun;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import dev.sugawa.serverunneedglobalip.core.udp.UdpEndpoint;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.ByteBuffer;
import java.time.Duration;
import java.util.HexFormat;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

/** loopbackの偽STUNサーバでNATの判定を確かめる. */
class NatCheckerTest {
    /** RFC 5769の192.0.2.1:32853を表すXOR-MAPPED-ADDRESS. */
    private static final String MAPPED = "002000080001a147e112a643";

    /** 192.0.2.1:32852を表すXOR-MAPPED-ADDRESS. */
    private static final String OTHER_PORT = "002000080001a146e112a643";

    /** 10.0.0.1:1を表すMAPPED-ADDRESS. */
    private static final String LEGACY = "00010008000100010a000001";

    /** 知らない任意の属性と, 4バイトに揃えるための余白. */
    private static final String SOFTWARE = "8022000178000000";

    @Test
    void returnsAddressDespiteLossAndInvalidResponses() throws Exception {
        AtomicInteger requests = new AtomicInteger();
        try (FakeStunServer lossy =
                        new FakeStunServer(request ->
                                requests.getAndIncrement() == 0
                                        ? List.of()
                                        : List.of(
                                                wrongTransaction(request),
                                                wrongLength(request),
                                                truncatedAttribute(request),
                                                success(request, SOFTWARE + LEGACY + MAPPED)));
                FakeStunServer normal =
                        new FakeStunServer(request -> List.of(success(request, MAPPED)));
                UdpEndpoint endpoint = UdpEndpoint.open(0)) {
            NatChecker checker = checker(endpoint, lossy, normal, Duration.ofSeconds(3));

            assertEquals(new InetSocketAddress("192.0.2.1", 32853), checker.check());
            assertEquals(1, normal.clients().size());
            assertEquals(normal.clients(), lossy.clients());
        }
    }

    @Test
    void rejectsDifferentPortsAsSymmetricNat() throws Exception {
        try (FakeStunServer first =
                        new FakeStunServer(request -> List.of(success(request, MAPPED)));
                FakeStunServer second =
                        new FakeStunServer(request -> List.of(success(request, OTHER_PORT)));
                UdpEndpoint endpoint = UdpEndpoint.open(0)) {
            NatChecker checker = checker(endpoint, first, second, Duration.ofSeconds(3));

            assertThrows(UnSupportedNATException.class, checker::check);
        }
    }

    @Test
    void failsWhenOneServerDoesNotAnswer() throws Exception {
        try (FakeStunServer normal =
                        new FakeStunServer(request -> List.of(success(request, MAPPED)));
                FakeStunServer silent = new FakeStunServer(request -> List.of());
                UdpEndpoint endpoint = UdpEndpoint.open(0)) {
            NatChecker checker = checker(endpoint, normal, silent, Duration.ofMillis(50));

            assertThrows(StunConnectionFaildException.class, checker::check);
        }
    }

    @Test
    void failsWhenAnswerHasNoXorMappedAddress() throws Exception {
        try (FakeStunServer normal =
                        new FakeStunServer(request -> List.of(success(request, MAPPED)));
                FakeStunServer legacy =
                        new FakeStunServer(request -> List.of(success(request, LEGACY)));
                UdpEndpoint endpoint = UdpEndpoint.open(0)) {
            NatChecker checker = checker(endpoint, normal, legacy, Duration.ofSeconds(3));

            assertThrows(StunConnectionFaildException.class, checker::check);
        }
    }

    /** 再送の間隔を短くした判定を作る. */
    private static NatChecker checker(
            UdpEndpoint endpoint, FakeStunServer first, FakeStunServer second, Duration timeout)
            throws IOException {
        return new NatChecker(
                endpoint, first.address(), second.address(), timeout, Duration.ofMillis(20));
    }

    /** 要求に対応する成功応答を作る. */
    private static ByteBuffer success(ByteBuffer request, String attributes) {
        byte[] body = HexFormat.of().parseHex(attributes);
        return ByteBuffer.allocate(20 + body.length)
                .putShort((short) 0x0101)
                .putShort((short) body.length)
                .put(request.slice(4, 16))
                .put(body);
    }

    /** transaction IDが1bit違う応答. */
    private static ByteBuffer wrongTransaction(ByteBuffer request) {
        ByteBuffer response = success(request, OTHER_PORT);
        return response.put(19, (byte) (response.get(19) ^ 1));
    }

    /** ヘッダの長さが実際より長い応答. */
    private static ByteBuffer wrongLength(ByteBuffer request) {
        return success(request, OTHER_PORT).putShort(2, (short) 16);
    }

    /** 属性の長さがメッセージを超える応答. */
    private static ByteBuffer truncatedAttribute(ByteBuffer request) {
        return success(request, OTHER_PORT).putShort(22, (short) 0xFFFF);
    }
}
