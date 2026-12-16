package dev.sugawa.serverunneedglobalip.core.srvus;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.jcraft.jsch.JSchException;
import org.junit.jupiter.api.Test;

/** 相手が送った文字列でログが乱れないことを確かめる. */
class FailureReasonTest {
    @Test
    void removesControlCharactersAndLimitsLength() {
        String reason = FailureReason.of(new JSchException("a\u001b[31m\n‮" + "x".repeat(999)));

        assertTrue(reason.contains("a?[31m??x"), reason);
        assertEquals(200, reason.length());
    }
}
