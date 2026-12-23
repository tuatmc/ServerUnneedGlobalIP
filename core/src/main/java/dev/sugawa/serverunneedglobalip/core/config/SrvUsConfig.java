package dev.sugawa.serverunneedglobalip.core.config;

/**
 * Settings used only in SRV_US mode.
 *
 * @param key SSH private key file. If empty, the key in the default location is used, or created if
 *     there is none
 * @param user GitHub or GitLab user name. May be empty
 * @param typeToGenerate type of the key to use when {@code key} is empty
 */
public record SrvUsConfig(String key, String user, SshKeyType typeToGenerate) {}
