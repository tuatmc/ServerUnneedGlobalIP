package dev.sugawa.serverunneedglobalip.core.session;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.sugawa.serverunneedglobalip.core.packet.Packet;
import java.nio.ByteBuffer;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Tests when HELLO is sent and how it is answered, with times passed as numbers. */
class HelloHandshakeTest {
    private static final Duration TIMEOUT = Duration.ofSeconds(5);
    private static final Packet HELLO = new Packet.Hello();
    private static final Packet DATA = new Packet.Data(0, 0, false, ByteBuffer.allocate(1));

    @Test
    void spreadsHellosOverTimeoutThenExpires() {
        HelloHandshake handshake = new HelloHandshake(Role.CLIENT, TIMEOUT, 3, 0);

        assertEquals(Arrays.asList(0L, 1666L, 3333L), sendTimesMillis(handshake));
        assertTrue(handshake.isExpired());

        handshake.receive(HELLO);
        assertFalse(handshake.isEstablished());
    }

    @Test
    void limitsRateForHugeCountWithoutExtendingTimeout() {
        HelloHandshake handshake =
                new HelloHandshake(Role.CLIENT, TIMEOUT, Integer.MAX_VALUE, Long.MAX_VALUE);

        assertEquals(100, sendTimesMillis(handshake).size());
        assertTrue(handshake.isExpired());
    }

    @Test
    void serverRepliesToEveryHelloClientCanSendButClientOnlyOnce() {
        HelloHandshake server = new HelloHandshake(Role.SERVER, TIMEOUT, 3, 0);
        HelloHandshake client = new HelloHandshake(Role.CLIENT, TIMEOUT, 3, 0);

        assertEquals(Arrays.asList(true, true, false), repliesTo(server, HELLO, HELLO, DATA));
        assertEquals(Arrays.asList(true, true, false), repliesTo(server, HELLO, HELLO, HELLO));
        assertEquals(Arrays.asList(true, false, false), repliesTo(client, DATA, HELLO, HELLO));
        assertTrue(server.isEstablished() && client.isEstablished());
    }

    /**
     * Advances from deadline to deadline until the handshake gives up, and collects the times when
     * HELLO was sent.
     */
    private static List<Long> sendTimesMillis(HelloHandshake handshake) {
        List<Long> times = new ArrayList<>();
        while (handshake.isWaiting()) {
            long now = handshake.nextDeadlineNanos().getAsLong();
            handshake.advance(now);
            if (handshake.pollHello()) {
                times.add(Duration.ofNanos(now).toMillis());
            }
        }
        return times;
    }

    /** Returns whether each packet was answered with HELLO. */
    private static List<Boolean> repliesTo(HelloHandshake handshake, Packet... packets) {
        List<Boolean> replies = new ArrayList<>();
        for (Packet packet : packets) {
            handshake.receive(packet);
            replies.add(handshake.pollHello());
        }
        return replies;
    }
}
