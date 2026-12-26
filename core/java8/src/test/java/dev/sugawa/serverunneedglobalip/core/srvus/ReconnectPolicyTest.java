package dev.sugawa.serverunneedglobalip.core.srvus;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/** Tests that the delay grows while failures continue and resets after a long connection. */
class ReconnectPolicyTest {
    private static final ReconnectPolicy POLICY = ReconnectPolicy.DEFAULT;

    @Test
    void backsOffUntilConnectionLasts() {
        List<Long> delays =
                Stream.iterate(Duration.ZERO, delay -> POLICY.nextDelay(delay, Duration.ZERO))
                        .skip(1)
                        .limit(7)
                        .map(Duration::getSeconds)
                        .collect(Collectors.toList());
        assertEquals(Arrays.asList(1L, 2L, 4L, 8L, 16L, 30L, 30L), delays);

        Duration longest = Duration.ofSeconds(30);
        assertEquals(longest, POLICY.nextDelay(longest, Duration.ofSeconds(29)));
        assertEquals(Duration.ofSeconds(1), POLICY.nextDelay(longest, Duration.ofSeconds(30)));
    }
}
