package dev.sugawa.serverunneedglobalip.core.stream;

/**
 * Conversion between a seqnum, which wraps around at 32 bits, and a 64-bit position, which does not
 * wrap around.
 */
final class StreamPosition {
    private StreamPosition() {}

    /** Returns the position closest to the reference among those the seqnum can point to. */
    static long fromSeqnum(int seqnum, long reference) {
        return reference + (seqnum - (int) reference);
    }

    /** Converts the position to a seqnum. */
    static int toSeqnum(long position) {
        return (int) position;
    }
}
