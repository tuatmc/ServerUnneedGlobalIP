package dev.sugawa.serverunneedglobalip.core.srvus;

import com.jcraft.jsch.HostKey;
import com.jcraft.jsch.JSch;
import com.jcraft.jsch.JSchException;
import dev.sugawa.serverunneedglobalip.core.LogText;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * Host key of srv.us. Accepted and saved to a file on the first connection; after that, only the
 * same key is accepted.
 */
final class HostKeys {
    /** Logger. */
    private static final Logger LOGGER = LogManager.getLogger(HostKeys.class);

    /** jsch instance that holds the key. */
    private final JSch jsch;

    /** File in the OpenSSH known_hosts format. */
    private final Path file;

    private HostKeys(JSch jsch, Path file) {
        this.jsch = jsch;
        this.file = file;
    }

    /**
     * Reads the file, or creates it if it does not exist. Checked in advance because jsch does not
     * save to a missing file and treats an unreadable file as missing.
     */
    static HostKeys load(JSch jsch, Path file) throws SrvUsException {
        try {
            Files.createDirectories(file.getParent());
            if (!Files.exists(file, LinkOption.NOFOLLOW_LINKS)) {
                Files.createFile(file);
            }
            Files.readAllBytes(file);
            jsch.setKnownHosts(file.toString());
            return new HostKeys(jsch, file);
        } catch (IOException | JSchException e) {
            throw new SrvUsException(
                    "Could not use the srv.us host key file "
                            + file
                            + ". Check the permissions of the file and its directory. Reason: "
                            + e,
                    e);
        }
    }

    /** Returns whether a key is saved. */
    boolean isKnown() {
        return known().length > 0;
    }

    /** Reports the key accepted for the first time and whether it was saved. */
    void reportAccepted() {
        HostKey key = known()[0];
        String fingerprint = key.getFingerPrint(jsch);
        if (isSaved(key)) {
            LOGGER.info(
                    "Saved the srv.us host key. {} {} ({})",
                    LogText.of(key.getType()),
                    LogText.of(fingerprint),
                    LogText.of(file));
        } else {
            LOGGER.warn(
                    "Could not save the srv.us host key to {}. A changed key will go unnoticed on the"
                            + " next start. Check the file permissions and free space. {} {}",
                    LogText.of(file),
                    LogText.of(key.getType()),
                    LogText.of(fingerprint));
        }
    }

    /** Creates the exception for a key that does not match. */
    HostKeyMismatchException mismatch() {
        return new HostKeyMismatchException(
                "The srv.us host key differs from the saved one, so the connection was stopped."
                        + " Someone may be eavesdropping on the connection. Only if you have"
                        + " confirmed that srv.us changed its key, delete "
                        + file
                        + " and restart the server");
    }

    /** Returns the keys of srv.us. */
    private HostKey[] known() {
        return jsch.getHostKeyRepository().getHostKey(SshConnection.HOST, null);
    }

    /** Returns whether the key is written in the file. jsch does not report a failure to save. */
    private boolean isSaved(HostKey key) {
        try {
            return new String(Files.readAllBytes(file), StandardCharsets.ISO_8859_1)
                    .contains(key.getKey());
        } catch (IOException e) {
            return false;
        }
    }
}
