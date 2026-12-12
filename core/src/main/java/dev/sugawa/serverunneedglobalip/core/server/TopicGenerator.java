package dev.sugawa.serverunneedglobalip.core.server;

import java.security.SecureRandom;

/** 推測されにくいトピックを作る. */
final class TopicGenerator {
    /** 文字数. */
    private static final int LENGTH = 12;

    /** 乱数の取得元. */
    private static final SecureRandom RANDOM = new SecureRandom();

    private TopicGenerator() {}

    /** 小文字英数字のトピックを作る. */
    static String generate() {
        StringBuilder topic = new StringBuilder(LENGTH);
        for (int i = 0; i < LENGTH; i++) {
            int digit = RANDOM.nextInt(Character.MAX_RADIX);
            topic.append(Character.forDigit(digit, Character.MAX_RADIX));
        }
        return topic.toString();
    }
}
