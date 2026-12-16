package dev.sugawa.serverunneedglobalip.core.srvus;

import com.jcraft.jsch.JSchException;
import com.jcraft.jsch.KeyPair;
import dev.sugawa.serverunneedglobalip.core.config.SshKeyType;
import java.io.IOException;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** 秘密鍵のファイルと, 隣の公開鍵のファイル. 途中で止まっても壊れたファイルを残さないように, 別の名前で書いてから移す. */
final class SshKeyFile {
    /** ロガー. */
    private static final Logger LOGGER = LoggerFactory.getLogger(SshKeyFile.class);

    /** 鍵のコメント. */
    private static final String COMMENT = "serverunneedglobalip";

    /** 秘密鍵のファイル. */
    private final Path privateFile;

    /** 公開鍵のファイル. */
    private final Path publicFile;

    SshKeyFile(Path privateFile) {
        this.privateFile = privateFile;
        this.publicFile = withSuffix(privateFile, ".pub");
    }

    /** 秘密鍵を作って保存する. 前の鍵の公開鍵が残っていれば消す. */
    void create(SshKeyType type) throws SshKeyException {
        try {
            KeyPair pair = SshKeyPairs.generate(type);
            pair.setPublicKeyComment(COMMENT);
            Files.createDirectories(privateFile.getParent());
            Files.deleteIfExists(publicFile);
            writePrivateKey(pair);
        } catch (JSchException | IOException e) {
            throw new SshKeyException(
                    "SSHの鍵を" + privateFile + "に作れません. ディレクトリの権限と空き容量を確かめてください. 理由: " + e, e);
        }
    }

    /** 秘密鍵のファイルを読む. */
    byte[] readPrivateKey() throws SshKeyException {
        try {
            return Files.readAllBytes(privateFile);
        } catch (NoSuchFileException e) {
            throw new SshKeyException(
                    "SSHの秘密鍵" + privateFile + "がありません. KEYを正しいパスに直すか, 空にして新しい鍵を作ってください", e);
        } catch (IOException e) {
            throw unreadable(privateFile, e);
        }
    }

    /** 公開鍵のファイルがあるか. */
    boolean hasPublicKeyFile() {
        return Files.exists(publicFile, LinkOption.NOFOLLOW_LINKS);
    }

    /** 公開鍵のファイルが秘密鍵と合うことを確かめる. コメントは比べない. */
    void requireSamePublicKey(String publicKey) throws SshKeyException {
        String[] fields = readPublicKeyFile().strip().split("\\s+");
        if (fields.length < 2 || !publicKey.equals(fields[0] + " " + fields[1])) {
            throw new SshKeyException(
                    publicFile + "が秘密鍵" + privateFile + "と合いません. 正しい組に直すか, .pubのファイルを消してください");
        }
    }

    /** 公開鍵のファイルを作る. 接続には要らないので, 作れなければ警告して続ける. */
    void writePublicKey(String publicKey) {
        Path temporary = withSuffix(publicFile, ".tmp");
        try {
            Files.writeString(temporary, publicKey + " " + COMMENT + "\n");
            flushToDisk(temporary);
            Files.move(temporary, publicFile);
        } catch (IOException e) {
            LOGGER.warn("公開鍵のファイル{}を作れませんでした. このまま続けます. 理由: {}", publicFile, e.toString());
        }
    }

    /** 所有者だけの権限で書き, 既にある鍵を上書きせずに移す. 権限は新しく作ったときだけ付くので, 残ったファイルは先に消す. */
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

    /** 停電で中身が失われないようにする. */
    private static void flushToDisk(Path file) throws IOException {
        try (FileChannel channel = FileChannel.open(file, StandardOpenOption.WRITE)) {
            channel.force(true);
        }
    }

    /** コメントの文字コードを問わずに読む. */
    private String readPublicKeyFile() throws SshKeyException {
        try {
            return Files.readString(publicFile, StandardCharsets.ISO_8859_1);
        } catch (IOException e) {
            throw unreadable(publicFile, e);
        }
    }

    /** ファイルを読めないときの例外を作る. */
    private static SshKeyException unreadable(Path file, IOException cause) {
        return new SshKeyException(file + "を読めません. ファイルの権限を確かめてください. 理由: " + cause, cause);
    }

    /** 同じディレクトリの, 名前の後ろに文字を足したファイル. */
    private static Path withSuffix(Path file, String suffix) {
        return file.resolveSibling(file.getFileName() + suffix);
    }
}
