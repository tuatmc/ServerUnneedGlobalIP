package dev.sugawa.serverunneedglobalip.core.config;

/** Validates the values from ConfigProvider and groups them into settings. */
public final class ConfigManager {
    /** Source of the values. */
    private final ConfigReader reader;

    /**
     * Creates a manager with the given source.
     *
     * @param provider ConfigProvider passed by the runtime
     */
    public ConfigManager(ConfigProvider provider) {
        this.reader = new ConfigReader(provider);
    }

    /**
     * Reads the common settings.
     *
     * @return validated settings
     * @throws InvalidConfigException if a value is invalid
     */
    public CommonConfig common() throws InvalidConfigException {
        return new CommonConfig(
                reader.hostPort(ConfigItem.STUN1),
                reader.hostPort(ConfigItem.STUN2),
                reader.duration(ConfigItem.CHECK_TIMEOUT),
                reader.duration(ConfigItem.HELLO_TIMEOUT),
                reader.positiveInt(ConfigItem.HELLO_COUNT),
                reader.duration(ConfigItem.RETRANSMIT_TIMEOUT),
                reader.duration(ConfigItem.ACK_DELAY));
    }

    /**
     * Reads the server settings.
     *
     * @return validated settings
     * @throws InvalidConfigException if a value is invalid
     */
    public ServerConfig server() throws InvalidConfigException {
        return new ServerConfig(
                reader.ipv4OrEmpty(ConfigItem.SERVER_IP),
                reader.duration(ConfigItem.SERVERINFO_INTERVAL),
                reader.port(ConfigItem.SUG_PORT),
                reader.port(ConfigItem.HTTP_PORT),
                reader.oneOf(ConfigItem.MODE, SignalingMode.class),
                srvUs());
    }

    /** Reads the settings of SRV_US mode. */
    private SrvUsConfig srvUs() throws InvalidConfigException {
        return new SrvUsConfig(
                reader.read(ConfigItem.KEY),
                reader.read(ConfigItem.GITHUBLAB_USER),
                reader.oneOf(ConfigItem.GENERATE_KEY_TYPE, SshKeyType.class));
    }
}
