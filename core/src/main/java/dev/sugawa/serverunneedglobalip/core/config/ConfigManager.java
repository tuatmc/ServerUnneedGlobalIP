package dev.sugawa.serverunneedglobalip.core.config;

import dev.sugawa.serverunneedglobalip.core.SugException;
import java.time.Duration;
import java.util.regex.Pattern;

/** ConfigProviderの値を検証して設定にまとめる. */
public final class ConfigManager {
    /** トピックの最大文字数. */
    private static final int MAX_TOPIC_LENGTH = 43;

    /** URLに使えるトピックの文字. */
    private static final Pattern TOPIC_CHARACTERS = Pattern.compile("[A-Za-z0-9_-]*");

    /** Ntfyのキャッシュ期間. */
    private static final Duration NTFY_CACHE = Duration.ofHours(12);

    /** Ntfyモードの値. */
    private static final String MODE_NTFY = "Ntfy";

    /** HTTPモードの値. */
    private static final String MODE_HTTP = "HTTP";

    /** 値の取得元と書き込み先. */
    private final ConfigProvider provider;

    /** 値の取得元. */
    private final ConfigReader reader;

    /**
     * 取得元を指定して作る.
     *
     * @param provider ランタイムが渡すConfigProvider
     */
    public ConfigManager(ConfigProvider provider) {
        this.provider = provider;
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
                topic(),
                reader.ipv4OrEmpty(ConfigItem.SERVER_IP),
                serverinfoInterval(),
                reader.port(ConfigItem.SUG_PORT),
                reader.port(ConfigItem.HTTP_PORT),
                mode());
    }

    /**
     * トピックを設定ファイルに書く.
     *
     * @param topic 書くトピック
     * @throws SugException 書けないとき
     */
    public void saveTopic(String topic) throws SugException {
        provider.save(ConfigItem.TOPIC, topic);
    }

    /** 検証したトピックを返す. */
    private String topic() throws InvalidConfigException {
        String topic = reader.read(ConfigItem.TOPIC);
        if (topic.length() > MAX_TOPIC_LENGTH) {
            throw new InvalidConfigException(
                    ConfigItem.TOPIC, topic, "at most " + MAX_TOPIC_LENGTH + " characters");
        }
        if (!TOPIC_CHARACTERS.matcher(topic).matches()) {
            throw new InvalidConfigException(
                    ConfigItem.TOPIC, topic, "only A-Z, a-z, 0-9, _ and - are allowed");
        }
        return topic;
    }

    /** Ntfyのキャッシュより短い間隔を返す. */
    private Duration serverinfoInterval() throws InvalidConfigException {
        Duration interval = reader.duration(ConfigItem.SERVERINFO_INTERVAL);
        if (interval.compareTo(NTFY_CACHE) >= 0) {
            throw new InvalidConfigException(
                    ConfigItem.SERVERINFO_INTERVAL,
                    reader.read(ConfigItem.SERVERINFO_INTERVAL),
                    "must be under 12h");
        }
        return interval;
    }

    /** 大文字小文字を区別して読む. */
    private SignalingMode mode() throws InvalidConfigException {
        String mode = reader.read(ConfigItem.MODE);
        return switch (mode) {
            case MODE_NTFY -> SignalingMode.NTFY;
            case MODE_HTTP -> SignalingMode.HTTP;
            default ->
                    throw new InvalidConfigException(
                            ConfigItem.MODE, mode, "expected Ntfy or HTTP");
        };
    }
}
