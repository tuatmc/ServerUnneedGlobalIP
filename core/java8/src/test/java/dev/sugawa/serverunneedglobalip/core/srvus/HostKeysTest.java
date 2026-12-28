package dev.sugawa.serverunneedglobalip.core.srvus;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.jcraft.jsch.JSch;
import dev.sugawa.serverunneedglobalip.core.TestData;
import dev.sugawa.serverunneedglobalip.core.config.SshKeyType;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Tests that a saved host key is not missed, which would let a different key be accepted. */
class HostKeysTest {
    @TempDir Path directory;

    @Test
    void findsSavedKey() throws Exception {
        Path file = directory.resolve("new/known_hosts");
        assertFalse(HostKeys.load(new JSch(), file).isKnown());

        SshKey key = new SshKeyStore(directory).prepare("", SshKeyType.ECDSA);
        TestData.writeText(file, "srv.us " + key.publicKey() + "\n");
        assertTrue(HostKeys.load(new JSch(), file).isKnown());
    }

    @Test
    void rejectsUnreadableFile() {
        assertThrows(SrvUsException.class, () -> HostKeys.load(new JSch(), directory));
    }
}
