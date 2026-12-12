package dev.sugawa.serverunneedglobalip.core.stream;

import java.util.Optional;
import java.util.stream.IntStream;

/** DATAANDPROBEの成否から, DATAのpayloadの大きさを決める. */
final class PathMtuProber {
    /** 経路によらず届くとみなす大きさ. */
    private static final int INITIAL_SIZE = 1200;

    /** 上限より先に試す大きさ. 小さい順. */
    private static final int[] CANDIDATE_SIZES = {1240, 1360, 1380, 1414, 1420, 1452, 1460};

    /** 試す上限. プローブが落ちたら確定済みの大きさに下げる. */
    private int limit;

    /** 届くと確定した大きさ. */
    private int confirmedSize;

    /** ACK待ちのプローブ. */
    private Optional<Segment> inFlight = Optional.empty();

    /** payloadの最大バイト数を指定して作る. */
    PathMtuProber(int maxPayloadSize) {
        limit = maxPayloadSize;
        confirmedSize = Math.min(INITIAL_SIZE, maxPayloadSize);
    }

    /** 届くと確定した大きさ. */
    int confirmedSize() {
        return confirmedSize;
    }

    /** 次に試す大きさ. */
    int probeSize() {
        return IntStream.of(CANDIDATE_SIZES)
                .filter(size -> size > confirmedSize && size < limit)
                .findFirst()
                .orElse(limit);
    }

    /** 指定したバイト数のデータでプローブを送れるか. */
    boolean canProbe(int availableBytes) {
        return inFlight.isEmpty() && confirmedSize < limit && availableBytes >= probeSize();
    }

    /** プローブを送った. */
    void sent(Segment probe) {
        inFlight = Optional.of(probe);
    }

    /** ACKされた位置を反映し, プローブがすべて届いていれば大きさを確定する. */
    void acknowledge(long position) {
        inFlight.filter(probe -> probe.end() <= position).ifPresent(this::confirm);
    }

    /** 届いたプローブの大きさを確定する. */
    private void confirm(Segment probe) {
        confirmedSize = (int) (probe.end() - probe.start());
        inFlight = Optional.empty();
    }

    /**
     * 再送が必要になった位置を反映し, プローブの中ならプローブを終える.
     *
     * @return 落ちたプローブ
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
