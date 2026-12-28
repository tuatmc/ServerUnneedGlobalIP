package dev.sugawa.serverunneedglobalip.core.stun;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import dev.sugawa.serverunneedglobalip.core.TestData;
import dev.sugawa.serverunneedglobalip.core.udp.UdpEndpoint;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.ByteBuffer;
import java.time.Duration;
import java.util.Arrays;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

/** Tests the NAT check with fake STUN servers on the loopback address. */
class NatCheckerTest {
    /** XOR-MAPPED-ADDRESS for 192.0.2.1:32853 from RFC 5769. */
    private static final String MAPPED = "002000080001a147e112a643";

    /** XOR-MAPPED-ADDRESS for 192.0.2.1:32852. */
    private static final String OTHER_PORT = "002000080001a146e112a643";

    /** MAPPED-ADDRESS for 10.0.0.1:1. */
    private static final String LEGACY = "00010008000100010a000001";

    /** Unknown optional attribute, with padding to align it to 4 bytes. */
    private static final String SOFTWARE = "8022000178000000";

    @Test
    void returnsAddressDespiteLossAndInvalidResponses() throws Exception {
        AtomicInteger requests = new AtomicInteger();
        try (FakeStunServer lossy =
                        new FakeStunServer(request ->
                                requests.getAndIncrement() == 0
                                        ? Arrays.asList()
                                        : Arrays.asList(
                                                wrongTransaction(request),
                                                wrongLength(request),
                                                truncatedAttribute(request),
                                                success(request, SOFTWARE + LEGACY + MAPPED)));
                FakeStunServer normal =
                        new FakeStunServer(request -> Arrays.asList(success(request, MAPPED)));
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
                        new FakeStunServer(request -> Arrays.asList(success(request, MAPPED)));
                FakeStunServer second =
                        new FakeStunServer(request -> Arrays.asList(success(request, OTHER_PORT)));
                UdpEndpoint endpoint = UdpEndpoint.open(0)) {
            NatChecker checker = checker(endpoint, first, second, Duration.ofSeconds(3));

            assertThrows(UnSupportedNATException.class, checker::check);
        }
    }

    @Test
    void failsWhenOneServerDoesNotAnswer() throws Exception {
        try (FakeStunServer normal =
                        new FakeStunServer(request -> Arrays.asList(success(request, MAPPED)));
                FakeStunServer silent = new FakeStunServer(request -> Arrays.asList());
                UdpEndpoint endpoint = UdpEndpoint.open(0)) {
            NatChecker checker = checker(endpoint, normal, silent, Duration.ofMillis(50));

            assertThrows(StunConnectionFaildException.class, checker::check);
        }
    }

    @Test
    void failsWhenAnswerHasNoXorMappedAddress() throws Exception {
        try (FakeStunServer normal =
                        new FakeStunServer(request -> Arrays.asList(success(request, MAPPED)));
                FakeStunServer legacy =
                        new FakeStunServer(request -> Arrays.asList(success(request, LEGACY)));
                UdpEndpoint endpoint = UdpEndpoint.open(0)) {
            NatChecker checker = checker(endpoint, normal, legacy, Duration.ofSeconds(3));

            assertThrows(StunConnectionFaildException.class, checker::check);
        }
    }

    /** Creates a checker with a short retransmission interval. */
    private static NatChecker checker(
            UdpEndpoint endpoint, FakeStunServer first, FakeStunServer second, Duration timeout)
            throws IOException {
        return new NatChecker(
                endpoint, first.address(), second.address(), timeout, Duration.ofMillis(20));
    }

    /** Creates a success response that matches the request. */
    private static ByteBuffer success(ByteBuffer request, String attributes) {
        byte[] body = TestData.fromHex(attributes);
        return ByteBuffer.allocate(20 + body.length)
                .putShort((short) 0x0101)
                .putShort((short) body.length)
                .put(FakeStunServer.cookieAndTransactionId(request))
                .put(body);
    }

    /** Response whose transaction ID differs by one bit. */
    private static ByteBuffer wrongTransaction(ByteBuffer request) {
        ByteBuffer response = success(request, OTHER_PORT);
        return response.put(19, (byte) (response.get(19) ^ 1));
    }

    /** Response whose header length is longer than the actual length. */
    private static ByteBuffer wrongLength(ByteBuffer request) {
        return success(request, OTHER_PORT).putShort(2, (short) 16);
    }

    /** Response whose attribute length exceeds the message. */
    private static ByteBuffer truncatedAttribute(ByteBuffer request) {
        return success(request, OTHER_PORT).putShort(22, (short) 0xFFFF);
    }
}
