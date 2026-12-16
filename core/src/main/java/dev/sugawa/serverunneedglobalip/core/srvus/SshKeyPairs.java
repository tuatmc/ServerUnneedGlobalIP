package dev.sugawa.serverunneedglobalip.core.srvus;

import com.jcraft.jsch.JSch;
import com.jcraft.jsch.JSchException;
import com.jcraft.jsch.KeyPair;
import dev.sugawa.serverunneedglobalip.core.config.SshKeyType;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.Base64;

/** jschでの鍵の生成と読み取り. */
final class SshKeyPairs {
    /** ECDSAの鍵の長さ. */
    private static final int ECDSA_BITS = 256;

    /** RSAの鍵の長さ. */
    private static final int RSA_BITS = 3072;

    private SshKeyPairs() {}

    /** 鍵を作る. */
    static KeyPair generate(SshKeyType type) throws JSchException {
        JSch jsch = new JSch();
        return switch (type) {
            case ED25519 -> KeyPair.genKeyPair(jsch, KeyPair.ED25519);
            case ECDSA -> KeyPair.genKeyPair(jsch, KeyPair.ECDSA, ECDSA_BITS);
            case RSA -> KeyPair.genKeyPair(jsch, KeyPair.RSA, RSA_BITS);
        };
    }

    /** 秘密鍵から公開鍵を求める. */
    static String publicKeyOf(byte[] privateKey, Path file) throws SshKeyException {
        KeyPair pair = parse(privateKey, file);
        if (pair.isEncrypted()) {
            throw new SshKeyException("パスワード付きの鍵は使えません: " + file + ". パスワードの無い鍵をKEYに書いてください");
        }
        return pair.getKeyTypeString()
                + " "
                + Base64.getEncoder().encodeToString(pair.getPublicKeyBlob());
    }

    /** 秘密鍵を読む. jschの例外の文はファイルの中身を含むことがあるので, 捨てる. */
    private static KeyPair parse(byte[] privateKey, Path file) throws SshKeyException {
        KeyPair pair;
        try {
            pair = KeyPair.load(new JSch(), privateKey, null);
        } catch (JSchException | RuntimeException e) {
            throw unreadable(privateKey, file);
        }
        if (pair == null || !isSupported(pair)) {
            throw unreadable(privateKey, file);
        }
        return pair;
    }

    /** 自動で作れる種類の鍵か. 中身を読めない暗号化された鍵は, 種類が分からないことがある. */
    private static boolean isSupported(KeyPair pair) {
        return pair.isEncrypted()
                || switch (pair.getKeyType()) {
                    case KeyPair.ED25519, KeyPair.ECDSA, KeyPair.RSA -> true;
                    default -> false;
                };
    }

    /** 読めない理由と対処の例外を作る. */
    private static SshKeyException unreadable(byte[] content, Path file) {
        if (isPublicKey(content)) {
            return new SshKeyException(file + "は秘密鍵ではありません. .pubを除いたパスをKEYに書いてください");
        }
        return new SshKeyException(
                file
                        + "をSSHの秘密鍵として読めません. OpenSSHかPEMの形式の, ED25519, ECDSA, RSAの鍵をKEYに書いてください."
                        + " 新しい鍵を作るには, このファイルを別の場所に移してKEYを空にしてください (アドレスは変わります)");
    }

    /** OpenSSHの公開鍵の形か. */
    private static boolean isPublicKey(byte[] content) {
        String text = new String(content, StandardCharsets.ISO_8859_1);
        return text.startsWith("ssh-") || text.startsWith("ecdsa-");
    }
}
