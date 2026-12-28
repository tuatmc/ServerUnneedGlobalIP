package dev.sugawa.serverunneedglobalip.core.stun;

import java.security.SecureRandom;
import java.util.Objects;

/** 96-bit value that matches a response to its request. */
final class TransactionId {
    /** Generator of values that cannot be guessed. */
    private static final SecureRandom RANDOM = new SecureRandom();

    /** Upper 32 bits. */
    private final int high;

    /** Lower 64 bits. */
    private final long low;

    TransactionId(int high, long low) {
        this.high = high;
        this.low = low;
    }

    /** Creates a new value. */
    static TransactionId random() {
        return new TransactionId(RANDOM.nextInt(), RANDOM.nextLong());
    }

    /** Returns the upper 32 bits. */
    int high() {
        return high;
    }

    /** Returns the lower 64 bits. */
    long low() {
        return low;
    }

    /** Compares both parts. */
    @Override
    public boolean equals(Object other) {
        if (!(other instanceof TransactionId)) {
            return false;
        }
        TransactionId id = (TransactionId) other;
        return high == id.high && low == id.low;
    }

    /** Returns the hash code of both parts. */
    @Override
    public int hashCode() {
        return Objects.hash(high, low);
    }
}
