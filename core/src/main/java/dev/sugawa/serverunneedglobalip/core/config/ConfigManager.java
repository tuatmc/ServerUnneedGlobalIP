package dev.sugawa.serverunneedglobalip.core.config;

/** ConfigProviderの値を検証して設定にまとめる. */
public final class ConfigManager {
    /** HTTPモードの値. */
    private static final String MODE_HTTP = "HTTP";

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
                mode());
    }

    /** 大文字小文字を区別して読む. */
    private SignalingMode mode() throws InvalidConfigException {
        String mode = reader.read(ConfigItem.MODE);
        return switch (mode) {
            case MODE_HTTP -> SignalingMode.HTTP;
            default -> throw new InvalidConfigException(ConfigItem.MODE, mode, "expected HTTP");
        };
    }
}
