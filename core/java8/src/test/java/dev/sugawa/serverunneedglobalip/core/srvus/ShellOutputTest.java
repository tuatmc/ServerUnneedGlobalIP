package dev.sugawa.serverunneedglobalip.core.srvus;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.sugawa.serverunneedglobalip.core.DaemonThreads;
import dev.sugawa.serverunneedglobalip.core.TestData;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Arrays;
import java.util.concurrent.FutureTask;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** Tests that only usable host names are read from the srv.us output. */
class ShellOutputTest {
    private final ShellOutput output = new ShellOutput();

    @Test
    void readsHostsInGuidanceOrder() throws Exception {
        write("welcome\r\n1: https://abc.srv.us/, https://me-1.gl.srv.us/, https://me.gh.srv.us/");
        write("\r\n1: https://later.srv.us/\n");

        SrvUsAddresses addresses = output.awaitAddresses(Duration.ZERO);
        assertEquals(
                Arrays.asList("me.gh.srv.us", "me-1.gl.srv.us", "abc.srv.us"), addresses.hosts());
        assertTrue(addresses.hasUserName());
    }

    @Test
    void dropsUnusableHosts() throws Exception {
        write("1: https://a\u001b[31m.srv.us/, https://x.srv.us.example/, https://abc.srv.us/\n");

        SrvUsAddresses addresses = output.awaitAddresses(Duration.ZERO);
        assertEquals(Arrays.asList("abc.srv.us"), addresses.hosts());
        assertFalse(addresses.hasUserName());
    }

    @ParameterizedTest
    @ValueSource(ints = {0, ShellOutput.MAX_BYTES})
    void failsWithoutUsableHost(int precedingBytes) throws Exception {
        write(TestData.repeat("x", precedingBytes));
        write("\n1: https://-a.srv.us/, http://abc.srv.us/, https://abc.srv.us/path\n");
        if (precedingBytes > 0) {
            write("1: https://abc.srv.us/\n");
        }

        assertThrows(SrvUsException.class, () -> output.awaitAddresses(Duration.ZERO));
    }

    @Test
    void interruptDoesNotEndWait() throws Exception {
        FutureTask<Void> writing =
                new FutureTask<>(() -> {
                    Thread.sleep(50);
                    write("1: https://abc.srv.us/\n");
                    return null;
                });
        DaemonThreads.start("test-writer", writing);
        Thread.currentThread().interrupt();

        SrvUsAddresses addresses = output.awaitAddresses(Duration.ofSeconds(4));
        assertTrue(Thread.interrupted());
        assertEquals(Arrays.asList("abc.srv.us"), addresses.hosts());
    }

    private void write(String text) throws IOException {
        output.write(text.getBytes(StandardCharsets.ISO_8859_1));
    }
}
