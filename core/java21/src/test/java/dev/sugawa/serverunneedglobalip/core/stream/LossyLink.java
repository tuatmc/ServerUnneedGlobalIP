package dev.sugawa.serverunneedglobalip.core.stream;

import dev.sugawa.serverunneedglobalip.core.packet.Packet;
import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.util.PriorityQueue;
import java.util.Random;

/**
 * Two ends joined by a path that loses, reorders and duplicates packets, and drops large payloads.
 */
final class LossyLink {
    private static final long MILLIS = 1_000_000;

    private final Random random;
    private final double loss;
    private final int pathPayloadLimit;
    private final PriorityQueue<Delivery> inFlight = new PriorityQueue<>();
    final End a;
    final End b;
    long now;

    LossyLink(
            long seed,
            double loss,
            int pathPayloadLimit,
            StreamConfig config,
            int firstSeqnum,
            long startNanos) {
        random = new Random(seed);
        this.loss = loss;
        this.pathPayloadLimit = pathPayloadLimit;
        a = new End(config, firstSeqnum);
        b = new End(config, firstSeqnum);
        now = startNanos;
    }

    /** Advances the time to the next event and processes it. Returns false if nothing happens. */
    boolean step(long untilNanos) {
        long next = untilNanos;
        next = earlier(next, a.stream.nextDeadlineNanos().orElse(next));
        next = earlier(next, b.stream.nextDeadlineNanos().orElse(next));
        next = earlier(next, inFlight.isEmpty() ? next : inFlight.peek().at);
        now = next;
        while (!inFlight.isEmpty() && inFlight.peek().at - now <= 0) {
            Delivery delivery = inFlight.remove();
            delivery.to.stream.receive(delivery.packet, now);
            flush();
        }
        a.stream.advance(now);
        b.stream.advance(now);
        flush();
        return now != untilNanos;
    }

    void flush() {
        a.drain(b);
        b.drain(a);
    }

    private static long earlier(long x, long y) {
        return x - y <= 0 ? x : y;
    }

    private record Delivery(long at, End to, Packet packet) implements Comparable<Delivery> {
        @Override
        public int compareTo(Delivery other) {
            return Long.signum(at - other.at);
        }
    }

    final class End {
        final ReliableStream stream;
        final ByteArrayOutputStream received = new ByteArrayOutputStream();
        int largestData;
        int probesSent;

        End(StreamConfig config, int firstSeqnum) {
            stream = new ReliableStream(config, firstSeqnum);
        }

        private void drain(End peer) {
            stream.pollPacket().ifPresent(packet -> sendAll(packet, peer));
            stream.pollData().ifPresent(this::collectAll);
        }

        private void sendAll(Packet first, End peer) {
            for (Packet p = first; p != null; p = stream.pollPacket().orElse(null)) {
                count(p);
                for (int copies = random.nextInt(10) == 0 ? 2 : 1; copies > 0; copies--) {
                    if (random.nextDouble() >= loss && payloadSize(p) <= pathPayloadLimit) {
                        long delay = (20 + random.nextInt(20)) * MILLIS;
                        inFlight.add(new Delivery(now + delay, peer, p));
                    }
                }
            }
        }

        private void count(Packet packet) {
            if (packet instanceof Packet.Data data && data.probe()) {
                probesSent++;
            } else {
                largestData = Math.max(largestData, payloadSize(packet));
            }
        }

        private static int payloadSize(Packet packet) {
            return packet instanceof Packet.Data data ? data.payload().remaining() : 0;
        }

        private void collectAll(ByteBuffer first) {
            for (ByteBuffer d = first; d != null; d = stream.pollData().orElse(null)) {
                received.write(d.array(), d.arrayOffset() + d.position(), d.remaining());
            }
        }
    }
}
