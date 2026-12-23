package dev.sugawa.serverunneedglobalip.core.config;

/** Type of the SSH key to generate automatically. */
public enum SshKeyType {
    /** ED25519. */
    ED25519,
    /** ECDSA. The length is 256 bits. */
    ECDSA,
    /** RSA. The length is 3072 bits. */
    RSA
}
