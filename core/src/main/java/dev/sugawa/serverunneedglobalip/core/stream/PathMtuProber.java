package dev.sugawa.serverunneedglobalip.core.stream;

import java.util.Optional;
import java.util.stream.IntStream;

/** Prober that decides the payload size of DATA from whether each DATAANDPROBE gets through. */
final class PathMtuProber {
    /** Size assumed to get through on any path. */
    private static final int INITIAL_SIZE = 1200;

    /** Sizes to try before the limit, in ascending order. */
    private static final int[] CANDIDATE_SIZES = {1240, 1360, 1380, 1414, 1420, 1452, 1460};

    /** Largest size to try. Lowered to the confirmed size when a probe is dropped. */
    private int limit;

    /** Size confirmed to get through. */
    private int confirmedSize;

    /** Probe waiting for an ACK. */
    private Optional<Segment> inFlight = Optional.empty();

    /** Creates a prober with the maximum number of payload bytes. */
    PathMtuProber(int maxPayloadSize) {
        limit = maxPayloadSize;
        confirmedSize = Math.min(INITIAL_SIZE, maxPayloadSize);
    }

    /** Returns the size confirmed to get through. */
    int confirmedSize() {
        return confirmedSize;
    }

    /** Returns the next size to try. */
    int probeSize() {
        return IntStream.of(CANDIDATE_SIZES)
                .filter(size -> size > confirmedSize && size < limit)
                .findFirst()
                .orElse(limit);
    }

    /** Returns whether a probe can be sent with the given number of bytes of data. */
    boolean canProbe(int availableBytes) {
        return inFlight.isEmpty() && confirmedSize < limit && availableBytes >= probeSize();
    }

    /** Records that a probe was sent. */
    void sent(Segment probe) {
        inFlight = Optional.of(probe);
    }

    /** Applies the acknowledged position, and confirms the size if the whole probe has arrived. */
    void acknowledge(long position) {
        inFlight.filter(probe -> probe.end() <= position).ifPresent(this::confirm);
    }

    /** Confirms the size of the probe that arrived. */
    private void confirm(Segment probe) {
        confirmedSize = (int) (probe.end() - probe.start());
        inFlight = Optional.empty();
    }

    /**
     * Applies a position that needs retransmission, and ends probing if it is inside the probe.
     *
     * @return dropped probe
     */
    Optional<Segment> loseAt(long position) {
        Optional<Segment> lost = inFlight.filter(probe -> probe.contains(position));
        if (lost.isPresent()) {
            limit = confirmedSize;
            inFlight = Optional.empty();
        }
        return lost;
    }
}
