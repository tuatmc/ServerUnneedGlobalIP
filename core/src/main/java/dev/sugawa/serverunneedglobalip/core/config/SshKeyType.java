package dev.sugawa.serverunneedglobalip.core.config;

/** 自動で作るSSHの鍵の種類. */
public enum SshKeyType {
    /** ED25519. */
    ED25519,
    /** ECDSA. 長さは256. */
    ECDSA,
    /** RSA. 長さは3072. */
    RSA
}
