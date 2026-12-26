package dev.sugawa.serverunneedglobalip.core;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/** Tests of {@link LogText}. */
class LogTextTest {
    /** No pattern is left, even where removing a part would form a new one. */
    @Test
    void leavesNoDollarSign() {
        assertEquals("__{{x}", LogText.of("$${{x}"));
        assertEquals("_{_{lower:j}ndi:x}", LogText.of("${${lower:j}ndi:x}"));
    }
}
