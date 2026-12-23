package dev.sugawa.serverunneedglobalip.core.stream;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.sugawa.serverunneedglobalip.core.packet.Packet;
import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.OptionalLong;
import java.util.Random;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class ReliableStreamTest {
    private static final long MS = 1_000_000;
    private static final StreamConfig CONFIG =
            new StreamConfig(Duration.ofSeconds(1), Duration.ofMillis(100), 1200);

    private final ReliableStream stream = new ReliableStream(CONFIG);

    @Test
    void deliversBothDirectionsOverLossyLinkAcrossSeqnumWrap() {
        Random random = new Random(7);
        long start = Long.MAX_VALUE - 500 * MS;
        LossyLink link = new LossyLink(7, 0.1, 1240, probing(1460), -100_000, start);
        ByteArrayOutputStream fromA = new ByteArrayOutputStream();
        ByteArrayOutputStream fromB = new ByteArrayOutputStream();
        for (int i = 0; i < 200; i++) {
            writeRandom(random, link.a, fromA, link.now);
            writeRandom(random, link.b, fromB, link.now);
            link.flush();
            long nextWrite = link.now + 10 * MS;
            while (link.step(nextWrite)) {}
        }
        long limit = link.now + 20_000 * MS;
        while (link.a.stream.unackedBytes() + link.b.stream.unackedBytes() > 0) {
            assertTrue(link.step(limit), "not delivered within 20 seconds");
        }
        assertTrue(fromA.size() > 100_000 && fromB.size() > 100_000, "seqnum did not wrap");
        assertArrayEquals(fromA.toByteArray(), link.b.received.toByteArray());
        assertArrayEquals(fromB.toByteArray(), link.a.received.toByteArray());
    }

    @ParameterizedTest
    @CsvSource({
        "1460, 1460, 1460, 7",
        "1460, 1379, 1360, 3",
        "1460, 1200, 1200, 1",
        "1300, 1460, 1300, 2",
        "1200, 1460, 1200, 0",
    })
    void settlesOnLargestSizeThatPassesThePath(
            int maxPayloadSize, int pathLimit, int settled, int probes) {
        Random random = new Random(8);
        LossyLink link = new LossyLink(8, 0, pathLimit, probing(maxPayloadSize), 0, 0);
        ByteArrayOutputStream written = new ByteArrayOutputStream();
        for (int i = 0; i < 10; i++) {
            byte[] data = new byte[5000];
            random.nextBytes(data);
            written.writeBytes(data);
            link.a.stream.write(ByteBuffer.wrap(data), link.now);
            link.flush();
            long nextWrite = link.now + 500 * MS;
            while (link.step(nextWrite)) {}
        }
        assertArrayEquals(written.toByteArray(), link.b.received.toByteArray());
        assertEquals(settled, link.a.largestData);
        assertEquals(probes, link.a.probesSent);
    }

    @Test
    void resendsDroppedProbeInConfirmedSizeOncePerSeqnumOnGap() {
        ReliableStream prober = new ReliableStream(probing(1460), -600);
        prober.write(bytes(-600, 1239), 0);
        assertEquals(
                List.of(data(-600, -600, false, 1200), data(600, -600, false, 39)),
                packets(prober));
        prober.receive(new Packet.Ack(639, false), 0);

        prober.write(bytes(639, 2480), 0);
        Packet.Data probe = new Packet.Data(639, -600, true, false, bytes(639, 1240));
        assertEquals(
                List.of(probe, data(1879, -600, false, 1200), data(3079, -600, false, 40)),
                packets(prober));
        prober.receive(new Packet.Ack(639, true), 100 * MS);
        assertEquals(
                List.of(data(639, -600, false, 1200), data(1839, -600, false, 40)),
                packets(prober));
        prober.receive(new Packet.Ack(1839, true), 200 * MS);
        assertEquals(List.of(), packets(prober));

        prober.receive(new Packet.Ack(3119, false), 300 * MS);
        prober.write(bytes(3119, 1240), 300 * MS);
        assertEquals(
                List.of(data(3119, -600, false, 1200), data(4319, -600, false, 40)),
                packets(prober));
    }

    @Test
    void resendsRestOfProbeByTimeoutAcrossSeqnumWrapAndStopsProbing() {
        ReliableStream prober = new ReliableStream(probing(1460), -600);
        prober.write(bytes(-600, 1240), 0);
        packets(prober);
        prober.receive(new Packet.Ack(-200, false), 500 * MS);
        prober.advance(1000 * MS);
        assertEquals(
                List.of(data(-200, -600, false, 800), data(600, -600, false, 40)), packets(prober));

        prober.receive(new Packet.Ack(640, false), 1100 * MS);
        prober.write(bytes(640, 2400), 1100 * MS);
        assertEquals(
                List.of(data(640, -600, false, 1200), data(1840, -600, false, 1200)),
                packets(prober));
    }

    private static void writeRandom(
            Random random, LossyLink.End end, ByteArrayOutputStream written, long now) {
        byte[] data = new byte[random.nextInt(4) == 0 ? 0 : random.nextInt(4000)];
        random.nextBytes(data);
        written.writeBytes(data);
        end.stream.write(ByteBuffer.wrap(data), now);
    }

    @Test
    void retransmitsOncePerSeqnumOnGapAndHeadFirstOnTimeout() {
        stream.write(bytes(0, 2400), 0);
        assertEquals(List.of(data(0, 0, false, 1200), data(1200, 0, false, 1200)), packets());

        stream.receive(new Packet.Ack(0, false), 50 * MS);
        assertEquals(List.of(), packets());
        stream.receive(new Packet.Ack(0, true), 60 * MS);
        stream.receive(new Packet.Ack(0, true), 70 * MS);
        assertEquals(List.of(data(0, 0, false, 1200)), packets());

        stream.advance(999 * MS);
        assertEquals(List.of(), packets());
        stream.advance(1000 * MS);
        assertEquals(List.of(data(0, 0, false, 1200), data(1200, 0, false, 1200)), packets());
        assertEquals(OptionalLong.of(2000 * MS), stream.nextDeadlineNanos());
    }

    @Test
    void resendsOnlyUnackedPartAndIgnoresInvalidAcknums() {
        stream.write(bytes(0, 1000), 0);
        packets();
        stream.receive(new Packet.Ack(1001, true), 0);
        stream.receive(new Packet.Ack(-1, true), 0);
        assertEquals(1000, stream.unackedBytes());
        assertEquals(List.of(), packets());

        stream.receive(new Packet.Ack(400, true), 0);
        assertEquals(List.of(data(400, 0, false, 600)), packets());
    }

    @Test
    void sendsAckAfterDelayUnlessDataCarriesIt() {
        stream.receive(data(0, 0, false, 10), 0);
        stream.receive(data(20, 0, false, 10), 60 * MS);
        stream.advance(99 * MS);
        assertEquals(List.of(), packets());
        stream.advance(100 * MS);
        assertEquals(List.of(new Packet.Ack(10, true)), packets());

        stream.receive(data(10, 0, false, 10), 200 * MS);
        stream.write(bytes(0, 5), 250 * MS);
        assertEquals(List.of(data(0, 30, false, 5)), packets());
        stream.advance(300 * MS);
        assertEquals(List.of(), packets());

        stream.receive(data(0, 5, false, 10), 400 * MS);
        stream.advance(500 * MS);
        assertEquals(List.of(new Packet.Ack(30, false)), packets());
    }

    @Test
    void mergesOverlappingRangesAndDropsDataBeyondLimit() {
        stream.receive(data(4, 0, false, 4), 0);
        stream.receive(data(2, 0, false, 4), 0);
        stream.receive(data(ReliableStream.MAX_BUFFERED_BYTES, 0, false, 10), 0);
        stream.receive(data(0, 0, false, 3), 0);
        assertArrayEquals(bytes(0, 8).array(), received(stream));
        stream.advance(100 * MS);
        assertEquals(List.of(new Packet.Ack(8, false)), packets());
    }

    @Test
    void stopsAcceptingDataWhileReceivedDataIsNotTaken() {
        int size = 60_000;
        int accepted = Math.ceilDiv(ReliableStream.MAX_BUFFERED_BYTES, size);
        for (int i = 0; i <= accepted; i++) {
            stream.receive(data(i * size, 0, false, size), 0);
        }
        stream.advance(100 * MS);
        assertEquals(List.of(new Packet.Ack(accepted * size, false)), packets());

        stream.pollData();
        stream.receive(data(accepted * size, 0, false, size), 200 * MS);
        stream.advance(300 * MS);
        assertEquals(List.of(new Packet.Ack((accepted + 1) * size, false)), packets());
    }

    @Test
    void acksImmediatelyWhenGapBeforeFinIsFilled() {
        stream.receive(new Packet.Fin(20), 0);
        stream.advance(100 * MS);
        assertEquals(List.of(new Packet.Ack(0, true)), packets());
        stream.receive(data(10, 0, false, 11), 110 * MS);
        stream.receive(data(10, 0, false, 10), 110 * MS);
        assertFalse(stream.finished());

        stream.receive(data(0, 0, false, 10), 200 * MS);
        assertTrue(stream.finished());
        assertEquals(List.of(new Packet.Ack(20, false)), packets());
        assertArrayEquals(bytes(0, 20).array(), received(stream));
        assertEquals(0, stream.missingBytes());
    }

    @Test
    void givesUpMissingDataAtLimitAfterFirstFin() {
        stream.receive(data(0, 0, false, 10), 0);
        stream.receive(new Packet.Fin(5), 0);
        stream.receive(new Packet.Fin(30), 0);
        stream.receive(new Packet.Fin(10), 1000 * MS);
        stream.advance(4999 * MS);
        assertFalse(stream.finished());
        stream.advance(5000 * MS);
        assertTrue(stream.finished());
        assertEquals(20, stream.missingBytes());
        assertArrayEquals(bytes(0, 10).array(), received(stream));
    }

    @Test
    void keepsRetransmittingAfterFinUntilAckedOrLimit() {
        stream.write(bytes(0, 10), 0);
        stream.finish(0);
        stream.write(bytes(0, 10), 0);
        assertEquals(List.of(data(0, 0, false, 10), new Packet.Fin(10)), packets());

        stream.receive(data(0, 0, false, 10), 0);
        assertEquals(0, received(stream).length);
        stream.advance(1000 * MS);
        stream.finish(1000 * MS);
        assertEquals(List.of(data(0, 10, false, 10)), packets());
        stream.advance(4999 * MS);
        assertFalse(stream.finished());
        stream.advance(5000 * MS);
        assertTrue(stream.finished());
        assertFalse(stream.stalled());
    }

    @Test
    void finishesAtOnceWhenNothingIsUnackedOrBothSidesSentFin() {
        stream.finish(0);
        assertTrue(stream.finished());
        assertEquals(List.of(new Packet.Fin(0)), packets());

        ReliableStream both = new ReliableStream(CONFIG);
        both.write(bytes(0, 10), 0);
        both.finish(0);
        both.receive(new Packet.Fin(10), 0);
        assertTrue(both.finished());
        assertEquals(0, both.missingBytes());
    }

    @Test
    void stallsWhenFullAndAcknumStopsForThirtySeconds() {
        stream.write(ByteBuffer.allocate(ReliableStream.MAX_BUFFERED_BYTES + 1), 0);
        packets();
        stream.receive(new Packet.Ack(1, false), 10_000 * MS);
        stream.advance(39_999 * MS);
        assertFalse(stream.finished());
        stream.advance(40_000 * MS);
        assertTrue(stream.stalled() && stream.finished());
        assertEquals(List.of(new Packet.Fin(ReliableStream.MAX_BUFFERED_BYTES + 1)), packets());
        assertEquals(OptionalLong.empty(), stream.nextDeadlineNanos());
    }

    @Test
    void usesFinLimitInsteadOfStallAfterFinish() {
        stream.write(ByteBuffer.allocate(ReliableStream.MAX_BUFFERED_BYTES), 0);
        stream.finish(29_000 * MS);
        stream.advance(30_000 * MS);
        assertFalse(stream.finished());
        stream.advance(34_000 * MS);
        assertTrue(stream.finished());
        assertFalse(stream.stalled());
    }

    private static StreamConfig probing(int maxPayloadSize) {
        return new StreamConfig(CONFIG.retransmitTimeout(), CONFIG.ackDelay(), maxPayloadSize);
    }

    private List<Packet> packets() {
        return packets(stream);
    }

    private static List<Packet> packets(ReliableStream stream) {
        List<Packet> packets = new ArrayList<>();
        for (var p = stream.pollPacket(); p.isPresent(); p = stream.pollPacket()) {
            packets.add(p.get());
        }
        return packets;
    }

    private static byte[] received(ReliableStream stream) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        for (var d = stream.pollData(); d.isPresent(); d = stream.pollData()) {
            byte[] chunk = new byte[d.get().remaining()];
            d.get().get(chunk);
            out.writeBytes(chunk);
        }
        return out.toByteArray();
    }

    private static Packet.Data data(int seqnum, int acknum, boolean gap, int size) {
        return new Packet.Data(seqnum, acknum, false, gap, bytes(seqnum, size));
    }

    /** Data whose content is determined by the position. */
    private static ByteBuffer bytes(int start, int size) {
        byte[] data = new byte[size];
        for (int i = 0; i < size; i++) {
            data[i] = (byte) (start + i);
        }
        return ByteBuffer.wrap(data);
    }
}
