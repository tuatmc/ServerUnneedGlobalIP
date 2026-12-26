package dev.sugawa.serverunneedglobalip.core.srvus;

import com.jcraft.jsch.JSchException;
import com.jcraft.jsch.KeyPair;
import dev.sugawa.serverunneedglobalip.core.LogText;
import dev.sugawa.serverunneedglobalip.core.config.SshKeyType;
import java.io.IOException;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * Private key file and the public key file next to it. Each is written under another name and then
 * moved, so that stopping midway does not leave a broken file.
 */
final class SshKeyFile {
    /** Logger. */
    private static final Logger LOGGER = LogManager.getLogger(SshKeyFile.class);

    /** Comment of the key. */
    private static final String COMMENT = "serverunneedglobalip";

    /** Private key file. */
    private final Path privateFile;

    /** Public key file. */
    private final Path publicFile;

    SshKeyFile(Path privateFile) {
        this.privateFile = privateFile;
        this.publicFile = withSuffix(privateFile, ".pub");
    }

    /**
     * Creates and saves a private key. Deletes the public key if one is left from a previous key.
     */
    void create(SshKeyType type) throws SshKeyException {
        try {
            KeyPair pair = SshKeyPairs.generate(type);
            pair.setPublicKeyComment(COMMENT);
            Files.createDirectories(privateFile.getParent());
            Files.deleteIfExists(publicFile);
            writePrivateKey(pair);
        } catch (JSchException | IOException e) {
            throw new SshKeyException(
                    "Could not create the SSH key at "
                            + privateFile
                            + ". Check the permissions and free space of the directory. Reason: "
                            + e,
                    e);
        }
    }

    /** Reads the private key file. */
    byte[] readPrivateKey() throws SshKeyException {
        try {
            return Files.readAllBytes(privateFile);
        } catch (NoSuchFileException e) {
            throw new SshKeyException(
                    "The SSH private key "
                            + privateFile
                            + " does not exist. Fix the path in KEY, or set KEY to empty to use the"
                            + " key in "
                            + SshKeyStore.DEFAULT_DIRECTORY
                            + " (created if there is none)",
                    e);
        } catch (IOException e) {
            throw unreadable(privateFile, e);
        }
    }

    /** Returns whether the public key file exists. */
    boolean hasPublicKeyFile() {
        return Files.exists(publicFile, LinkOption.NOFOLLOW_LINKS);
    }

    /** Checks that the public key file matches the private key. Does not compare the comment. */
    void requireSamePublicKey(String publicKey) throws SshKeyException {
        String[] fields = readPublicKeyFile().trim().split("\\s+");
        if (fields.length < 2 || !publicKey.equals(fields[0] + " " + fields[1])) {
            throw new SshKeyException(
                    "The public key file "
                            + publicFile
                            + " does not match the private key "
                            + privateFile
                            + ". Make them a matching pair, or delete the .pub file");
        }
    }

    /**
     * Creates the public key file. It is not needed to connect, so on failure this logs a warning
     * and continues.
     */
    void writePublicKey(String publicKey) {
        Path temporary = withSuffix(publicFile, ".tmp");
        try {
            String content = publicKey + " " + COMMENT + "\n";
            Files.write(temporary, content.getBytes(StandardCharsets.UTF_8));
            flushToDisk(temporary);
            Files.move(temporary, publicFile);
        } catch (IOException e) {
            LOGGER.warn(
                    "Could not create the public key file {}. Continuing without it. Reason: {}",
                    LogText.of(publicFile),
                    LogText.of(e));
        }
    }

    /**
     * Writes the file with owner-only permissions and moves it without overwriting an existing key.
     * The permissions are set only when the file is newly created, so a leftover file is deleted
     * first.
     */
    private void writePrivateKey(KeyPair pair) throws JSchException, IOException {
        Path temporary = withSuffix(privateFile, ".tmp");
        Files.deleteIfExists(temporary);
        try {
            pair.writeOpenSSHv1PrivateKey(temporary.toString());
            flushToDisk(temporary);
            Files.move(temporary, privateFile);
        } finally {
            Files.deleteIfExists(temporary);
        }
    }

    /** Keeps the contents from being lost in a power failure. */
    private static void flushToDisk(Path file) throws IOException {
        try (FileChannel channel = FileChannel.open(file, StandardOpenOption.WRITE)) {
            channel.force(true);
        }
    }

    /** Reads the file whatever the character encoding of the comment is. */
    private String readPublicKeyFile() throws SshKeyException {
        try {
            return new String(Files.readAllBytes(publicFile), StandardCharsets.ISO_8859_1);
        } catch (IOException e) {
            throw unreadable(publicFile, e);
        }
    }

    /** Creates the exception for a file that cannot be read. */
    private static SshKeyException unreadable(Path file, IOException cause) {
        return new SshKeyException(
                "Could not read " + file + ". Check the file permissions. Reason: " + cause, cause);
    }

    /** Returns the file in the same directory with the suffix added to its name. */
    private static Path withSuffix(Path file, String suffix) {
        return file.resolveSibling(file.getFileName() + suffix);
    }
}
