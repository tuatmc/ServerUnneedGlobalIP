package dev.sugawa.serverunneedglobalip.core.srvus;

import com.jcraft.jsch.HostKey;
import com.jcraft.jsch.JSch;
import com.jcraft.jsch.JSchException;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** srv.usのホスト鍵. 初めての接続で受け入れてファイルに保存し, 次からは同じ鍵だけを受け入れる. */
final class HostKeys {
    /** ロガー. */
    private static final Logger LOGGER = LoggerFactory.getLogger(HostKeys.class);

    /** 鍵を持つjsch. */
    private final JSch jsch;

    /** OpenSSHのknown_hostsの形式のファイル. */
    private final Path file;

    private HostKeys(JSch jsch, Path file) {
        this.jsch = jsch;
        this.file = file;
    }

    /** ファイルを読む. 無ければ作る. jschは無いファイルに保存せず, 読めないファイルを無いものとして扱うので, 先に確かめる. */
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

    /** 保存した鍵があるか. */
    boolean isKnown() {
        return known().length > 0;
    }

    /** 初めて受け入れた鍵と, 保存できたかを知らせる. */
    void reportAccepted() {
        HostKey key = known()[0];
        String fingerprint = key.getFingerPrint(jsch);
        if (isSaved(key)) {
            LOGGER.info("Saved the srv.us host key. {} {} ({})", key.getType(), fingerprint, file);
        } else {
            LOGGER.warn(
                    "Could not save the srv.us host key to {}. A changed key will go unnoticed on the"
                            + " next start. Check the file permissions and free space. {} {}",
                    file,
                    key.getType(),
                    fingerprint);
        }
    }

    /** 鍵が合わなかったときの例外を作る. */
    HostKeyMismatchException mismatch() {
        return new HostKeyMismatchException(
                "The srv.us host key differs from the saved one, so the connection was stopped."
                        + " Someone may be eavesdropping on the connection. Only if you have"
                        + " confirmed that srv.us changed its key, delete "
                        + file
                        + " and restart the server");
    }

    /** srv.usの鍵. */
    private HostKey[] known() {
        return jsch.getHostKeyRepository().getHostKey(SshConnection.HOST, null);
    }

    /** ファイルに書かれているか. jschは保存の失敗を知らせない. */
    private boolean isSaved(HostKey key) {
        try {
            return Files.readString(file, StandardCharsets.ISO_8859_1).contains(key.getKey());
        } catch (IOException e) {
            return false;
        }
    }
}
