package dev.sugawa.serverunneedglobalip.core.srvus;

import com.jcraft.jsch.JSch;
import com.jcraft.jsch.JSchException;
import com.jcraft.jsch.KeyPair;
import dev.sugawa.serverunneedglobalip.core.config.SshKeyType;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.Base64;

/** Key generation and reading with jsch. */
final class SshKeyPairs {
    /** Length of an ECDSA key in bits. */
    private static final int ECDSA_BITS = 256;

    /** Length of an RSA key in bits. */
    private static final int RSA_BITS = 3072;

    private SshKeyPairs() {}

    /** Generates a key. */
    static KeyPair generate(SshKeyType type) throws JSchException {
        JSch jsch = new JSch();
        switch (type) {
            case ED25519:
                return KeyPair.genKeyPair(jsch, KeyPair.ED25519);
            case ECDSA:
                return KeyPair.genKeyPair(jsch, KeyPair.ECDSA, ECDSA_BITS);
            case RSA:
                return KeyPair.genKeyPair(jsch, KeyPair.RSA, RSA_BITS);
            default:
                throw new AssertionError(type);
        }
    }

    /** Derives the public key from the private key. */
    static String publicKeyOf(byte[] privateKey, Path file) throws SshKeyException {
        KeyPair pair = parse(privateKey, file);
        if (pair.isEncrypted()) {
            throw new SshKeyException(
                    "A key protected by a passphrase cannot be used: "
                            + file
                            + ". Set KEY to a key without a passphrase");
        }
        return pair.getKeyTypeString()
                + " "
                + Base64.getEncoder().encodeToString(pair.getPublicKeyBlob());
    }

    /**
     * Reads the private key. The message of a jsch exception can contain the file contents, so it
     * is discarded.
     */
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

    /**
     * Returns whether the key is of a type that can be generated automatically. The type of an
     * encrypted key whose contents cannot be read may be unknown.
     */
    private static boolean isSupported(KeyPair pair) {
        int type = pair.getKeyType();
        return pair.isEncrypted()
                || type == KeyPair.ED25519
                || type == KeyPair.ECDSA
                || type == KeyPair.RSA;
    }

    /** Creates the exception with the reason the key cannot be read and what to do. */
    private static SshKeyException unreadable(byte[] content, Path file) {
        if (isPublicKey(content)) {
            return new SshKeyException(
                    file + " is not a private key. Set KEY to the path without .pub");
        }
        return new SshKeyException(
                file
                        + " cannot be read as an SSH private key. Set KEY to an ED25519, ECDSA, or RSA"
                        + " key made with ssh-keygen. If KEY is empty, the key of type"
                        + " GENERATE_KEY_TYPE in "
                        + SshKeyStore.DEFAULT_DIRECTORY
                        + " is used, and created only if there is none. To create a new key, move"
                        + " that key elsewhere and set KEY to empty (the server address will"
                        + " change)");
    }

    /** Returns whether the content has the form of an OpenSSH public key. */
    private static boolean isPublicKey(byte[] content) {
        String text = new String(content, StandardCharsets.ISO_8859_1);
        return text.startsWith("ssh-") || text.startsWith("ecdsa-");
    }
}
