package dev.sugawa.serverunneedglobalip.core.stun;

import java.security.SecureRandom;

/**
 * 要求と応答を対応づける96bitの値.
 *
 * @param high 上位32bit
 * @param low 下位64bit
 */
record TransactionId(int high, long low) {
    /** 推測されない値の生成元. */
    private static final SecureRandom RANDOM = new SecureRandom();

    /** 新しい値を作る. */
    static TransactionId random() {
        return new TransactionId(RANDOM.nextInt(), RANDOM.nextLong());
    }
}
