package dev.sugawa.serverunneedglobalip.core.config;

/** ConfigProviderの値を検証して設定にまとめる. */
public final class ConfigManager {
    /** 値の取得元. */
    private final ConfigReader reader;

    /**
     * 取得元を指定して作る.
     *
     * @param provider ランタイムが渡すConfigProvider
     */
    public ConfigManager(ConfigProvider provider) {
        this.reader = new ConfigReader(provider);
    }

    /**
     * 共通の設定を読む.
     *
     * @return 検証済みの設定
     * @throws InvalidConfigException 値が不正なとき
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
     * サーバの設定を読む.
     *
     * @return 検証済みの設定
     * @throws InvalidConfigException 値が不正なとき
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

    /** SRV_USモードの設定を読む. */
    private SrvUsConfig srvUs() throws InvalidConfigException {
        return new SrvUsConfig(
                reader.read(ConfigItem.KEY),
                reader.read(ConfigItem.GITHUBLAB_USER),
                reader.oneOf(ConfigItem.GENERATE_KEY_TYPE, SshKeyType.class));
    }
}
