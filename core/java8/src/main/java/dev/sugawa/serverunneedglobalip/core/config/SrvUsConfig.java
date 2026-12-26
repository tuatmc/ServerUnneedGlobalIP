package dev.sugawa.serverunneedglobalip.core.config;

/** Settings used only in SRV_US mode. */
public final class SrvUsConfig {
    /**
     * SSH private key file. If empty, the key in the default location is used, or created if there
     * is none.
     */
    private final String key;

    /** GitHub or GitLab user name. May be empty. */
    private final String user;

    /** Type of the key to use when {@link #key} is empty. */
    private final SshKeyType typeToGenerate;

    public SrvUsConfig(String key, String user, SshKeyType typeToGenerate) {
        this.key = key;
        this.user = user;
        this.typeToGenerate = typeToGenerate;
    }

    /** Returns the SSH private key file. If empty, the key in the default location is used. */
    public String key() {
        return key;
    }

    /** Returns the GitHub or GitLab user name. May be empty. */
    public String user() {
        return user;
    }

    /** Returns the type of the key to use when {@link #key} is empty. */
    public SshKeyType typeToGenerate() {
        return typeToGenerate;
    }
}
