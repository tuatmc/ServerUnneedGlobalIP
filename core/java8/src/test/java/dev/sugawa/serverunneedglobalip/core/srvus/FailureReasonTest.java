package dev.sugawa.serverunneedglobalip.core.srvus;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.jcraft.jsch.JSchException;
import dev.sugawa.serverunneedglobalip.core.TestData;
import org.junit.jupiter.api.Test;

/** Tests that text sent by the peer does not garble the log. */
class FailureReasonTest {
    @Test
    void removesControlCharactersAndLimitsLength() {
        String reason =
                FailureReason.of(new JSchException("a\u001b[31m\n‮" + TestData.repeat("x", 999)));

        assertTrue(reason.contains("a?[31m??x"), reason);
        assertEquals(200, reason.length());
    }
}
