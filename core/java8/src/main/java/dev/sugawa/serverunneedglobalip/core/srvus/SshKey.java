package dev.sugawa.serverunneedglobalip.core.srvus;

import java.util.Optional;

/** SSH key used to connect to srv.us. */
public final class SshKey {
    /** Contents of the private key file. Must not be logged. */
    private final byte[] privateKey;

    /** Public key, as the type and Base64 separated by a space. */
    private final String publicKey;

    /** Value to write to KEY in the config. Present only if KEY was empty. */
    private final Optional<String> keyToSave;

    public SshKey(byte[] privateKey, String publicKey, Optional<String> keyToSave) {
        this.privateKey = privateKey;
        this.publicKey = publicKey;
        this.keyToSave = keyToSave;
    }

    /** Returns the contents of the private key file. Must not be logged. */
    public byte[] privateKey() {
        return privateKey;
    }

    /** Returns the public key, as the type and Base64 separated by a space. */
    public String publicKey() {
        return publicKey;
    }

    /** Returns the value to write to KEY in the config. Present only if KEY was empty. */
    public Optional<String> keyToSave() {
        return keyToSave;
    }
}
