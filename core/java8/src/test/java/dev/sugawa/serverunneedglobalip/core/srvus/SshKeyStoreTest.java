package dev.sugawa.serverunneedglobalip.core.srvus;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.jcraft.jsch.JSch;
import com.jcraft.jsch.JSchException;
import com.jcraft.jsch.KeyPair;
import dev.sugawa.serverunneedglobalip.core.TestData;
import dev.sugawa.serverunneedglobalip.core.config.SshKeyType;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.Arrays;
import java.util.Locale;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.condition.EnabledForJreRange;
import org.junit.jupiter.api.condition.JRE;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/**
 * Tests that keys are not lost and unusable keys are rejected. Key contents are not compared with
 * assertEquals, so that they do not appear in failure messages.
 */
class SshKeyStoreTest {
    @TempDir Path gameDirectory;

    private SshKeyStore store;

    private Path defaultDirectory;

    @BeforeEach
    void setUp() {
        store = new SshKeyStore(gameDirectory);
        defaultDirectory = gameDirectory.resolve("config/ServerUnneedGlobalIP");
    }

    @ParameterizedTest
    @EnumSource(mode = EnumSource.Mode.EXCLUDE, names = "ED25519")
    @Timeout(30)
    void reusesGeneratedKey(SshKeyType type) throws Exception {
        String path = "./config/ServerUnneedGlobalIP/" + type.name().toLowerCase(Locale.ROOT);
        SshKey generated = store.prepare("", type);

        assertEquals(Optional.of(path), generated.keyToSave());
        assertSameKey(generated, store.prepare("", type));
        SshKey configured = store.prepare(path, SshKeyType.ED25519);
        assertSameKey(generated, configured);
        assertEquals(Optional.empty(), configured.keyToSave());
    }

    /** Java 8 has no ED25519. */
    @Test
    @EnabledForJreRange(min = JRE.JAVA_15)
    void reusesGeneratedEd25519Key() throws Exception {
        reusesGeneratedKey(SshKeyType.ED25519);
    }

    @Test
    void recoversFromInterruptedGeneration() throws Exception {
        Files.createDirectories(defaultDirectory);
        Path privateFile = defaultDirectory.resolve("ecdsa");
        Path publicFile = defaultDirectory.resolve("ecdsa.pub");
        TestData.writeText(publicFile, "ecdsa-sha2-nistp256 b2xk");
        TestData.writeText(defaultDirectory.resolve("ecdsa.tmp"), "broken");

        SshKey generated = store.prepare("", SshKeyType.ECDSA);
        if (Files.getFileStore(privateFile).supportsFileAttributeView("posix")) {
            assertEquals(
                    "rw-------",
                    PosixFilePermissions.toString(Files.getPosixFilePermissions(privateFile)));
        }

        Files.delete(publicFile);
        assertSameKey(generated, store.prepare("", SshKeyType.ECDSA));
        assertTrue(TestData.readText(publicFile).startsWith(generated.publicKey() + " "));
    }

    @Test
    void keepsUnreadableDefaultKey() throws Exception {
        Files.createDirectories(defaultDirectory);
        Path file = defaultDirectory.resolve("ed25519");
        TestData.writeText(file, "broken");

        assertRejected("", "cannot be read");
        assertEquals("broken", TestData.readText(file));
    }

    @Test
    void rejectsEncryptedKey() throws Exception {
        ByteArrayOutputStream content = new ByteArrayOutputStream();
        generate().writeOpenSSHv1PrivateKey(content, "pass".getBytes(StandardCharsets.UTF_8), 1);
        Files.write(gameDirectory.resolve("id"), content.toByteArray());

        assertRejected("id", "passphrase");
    }

    @Test
    void checksPublicKeyFileOnlyWhenPresent() throws Exception {
        writePemKey();
        Path publicFile = gameDirectory.resolve("id.pub");

        SshKey key = store.prepare("id", SshKeyType.ED25519);
        assertFalse(Files.exists(publicFile));

        TestData.writeText(publicFile, key.publicKey() + " comment\r\n");
        assertSameKey(key, store.prepare("id", SshKeyType.ED25519));

        generate().writePublicKey(publicFile.toString(), "comment");
        assertRejected("id", "does not match");
        assertRejected("id.pub", "is not a private key");
    }

    @Test
    void doesNotRevealPastedPrivateKey() {
        String message = "Set KEY to the path of the private key file, not the contents of the key";

        assertEquals(message, rejectionOf("-----BEGIN OPENSSH PRIVATE KEY----- c2VjcmV0"));
        assertEquals(message, rejectionOf("c2VjcmV0\nc2VjcmV0\n"));
    }

    /**
     * Writes a key in a format for which reading by file name returns the adjacent .pub as the
     * public key.
     */
    private void writePemKey() throws JSchException, IOException {
        generate().writePrivateKey(gameDirectory.resolve("id").toString());
    }

    private void assertRejected(String key, String reason) {
        String message = rejectionOf(key);
        assertTrue(message.contains(reason), message);
    }

    private String rejectionOf(String key) {
        return assertThrows(SshKeyException.class, () -> store.prepare(key, SshKeyType.ED25519))
                .getMessage();
    }

    private static KeyPair generate() throws JSchException {
        return KeyPair.genKeyPair(new JSch(), KeyPair.ECDSA, 256);
    }

    private static void assertSameKey(SshKey expected, SshKey actual) {
        assertEquals(expected.publicKey(), actual.publicKey());
        assertTrue(Arrays.equals(expected.privateKey(), actual.privateKey()));
    }
}
