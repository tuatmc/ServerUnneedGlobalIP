package dev.sugawa.serverunneedglobalip.core.stun;

import java.security.SecureRandom;

/**
 * 96-bit value that matches a response to its request.
 *
 * @param high upper 32 bits
 * @param low lower 64 bits
 */
record TransactionId(int high, long low) {
    /** Generator of values that cannot be guessed. */
    private static final SecureRandom RANDOM = new SecureRandom();

    /** Creates a new value. */
    static TransactionId random() {
        return new TransactionId(RANDOM.nextInt(), RANDOM.nextLong());
    }
}
