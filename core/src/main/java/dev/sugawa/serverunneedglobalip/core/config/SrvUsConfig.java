package dev.sugawa.serverunneedglobalip.core.config;

/**
 * Settings used only in SRV_US mode.
 *
 * @param key SSH private key file. Generated automatically if empty
 * @param user GitHub or GitLab user name. May be empty
 * @param typeToGenerate type of the key to generate automatically
 */
public record SrvUsConfig(String key, String user, SshKeyType typeToGenerate) {}
