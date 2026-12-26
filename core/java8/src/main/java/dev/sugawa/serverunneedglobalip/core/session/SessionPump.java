package dev.sugawa.serverunneedglobalip.core.session;

import dev.sugawa.serverunneedglobalip.core.LogText;
import dev.sugawa.serverunneedglobalip.core.packet.Packet;
import dev.sugawa.serverunneedglobalip.core.packet.PacketCodec;
import dev.sugawa.serverunneedglobalip.core.udp.UdpEndpoint;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.concurrent.Future;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * Handles deadlines and sends packets, all on the timer thread. Sending never blocks the receive
 * thread.
 */
final class SessionPump {
    /** Logger. */
    private static final Logger LOGGER = LogManager.getLogger(SessionPump.class);

    /** Number of packets to send in a row. The rest is sent after the other sessions. */
    private static final int BATCH_SIZE = 64;

    /** Timer shared by all sessions. */
    private final ScheduledExecutorService timer;

    /** Socket used for sending. */
    private final UdpEndpoint endpoint;

    /** Destination. */
    private final InetSocketAddress peer;

    /** Stream that holds what to send. */
    private final SessionStream stream;

    /** Called when the disconnection completes without a relay. */
    private final Runnable onAbandoned;

    /** Whether a run is already scheduled. */
    private final AtomicBoolean requested = new AtomicBoolean();

    /** Scheduled run for the next deadline. Only the timer thread touches this. */
    private Future<?> nextDeadline;

    SessionPump(
            ScheduledExecutorService timer,
            UdpEndpoint endpoint,
            InetSocketAddress peer,
            SessionStream stream,
            Runnable onAbandoned) {
        this.timer = timer;
        this.endpoint = endpoint;
        this.peer = peer;
        this.stream = stream;
        this.onAbandoned = onAbandoned;
    }

    /** Handles the stream as soon as possible, because it has changed. */
    void request() {
        if (requested.compareAndSet(false, true)) {
            timer.execute(this::run);
        }
    }

    /** Handles deadlines and sending, and schedules the next run. */
    private void run() {
        requested.set(false);
        stream.advance();
        if (sendBatch()) {
            request();
            return;
        }
        scheduleNextDeadline();
        if (stream.isAbandoned()) {
            onAbandoned.run();
        }
    }

    /** Sends up to a fixed number of packets. Returns true if more may remain. */
    private boolean sendBatch() {
        for (int i = 0; i < BATCH_SIZE; i++) {
            Optional<Packet> packet = stream.pollPacket();
            if (!packet.isPresent()) {
                return false;
            }
            send(packet.get());
        }
        return true;
    }

    /** Sends a packet. Treats a failure like packet loss. */
    private void send(Packet packet) {
        try {
            endpoint.send(PacketCodec.encode(packet), peer);
        } catch (IOException e) {
            LOGGER.debug("Failed to send a UDP packet to {}", LogText.of(peer), e);
        }
    }

    /** Replaces the scheduled run with one for the next deadline. */
    private void scheduleNextDeadline() {
        if (nextDeadline != null) {
            nextDeadline.cancel(false);
        }
        OptionalLong deadline = stream.nextDeadlineNanos();
        nextDeadline =
                deadline.isPresent()
                        ? timer.schedule(
                                this::run,
                                deadline.getAsLong() - System.nanoTime(),
                                TimeUnit.NANOSECONDS)
                        : null;
    }
}
