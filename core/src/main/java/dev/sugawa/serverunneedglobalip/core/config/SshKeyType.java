package dev.sugawa.serverunneedglobalip.core.config;

/** Type of the SSH key to use when KEY is empty. It is created if there is none. */
public enum SshKeyType {
    /** ED25519. */
    ED25519,
    /** ECDSA. The length is 256 bits. */
    ECDSA,
    /** RSA. The length is 3072 bits. */
    RSA
}
