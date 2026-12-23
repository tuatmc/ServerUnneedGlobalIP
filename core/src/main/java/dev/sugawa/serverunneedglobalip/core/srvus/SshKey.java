package dev.sugawa.serverunneedglobalip.core.srvus;

import java.util.Optional;

/**
 * SSH key used to connect to srv.us.
 *
 * @param privateKey contents of the private key file. Must not be logged
 * @param publicKey public key, as the type and Base64 separated by a space
 * @param keyToSave value to write to KEY in the config. Present only if KEY was empty
 */
public record SshKey(byte[] privateKey, String publicKey, Optional<String> keyToSave) {}
