package dev.sugawa.serverunneedglobalip.core.config;

import java.util.List;

/**
 * Configの項目.
 *
 * @param <T> ファイル上の型.StringかInteger
 */
public final class ConfigItem<T> {
    /** STUNサーバ1のアドレス. */
    public static final ConfigItem<String> STUN1 =
            new ConfigItem<>(
                    "STUN1",
                    ConfigType.COMMON,
                    String.class,
                    "stun.l.google.com:19302",
                    "STUNサーバ1のアドレス (host:port)");

    /** STUNサーバ2のアドレス. */
    public static final ConfigItem<String> STUN2 =
            new ConfigItem<>(
                    "STUN2",
                    ConfigType.COMMON,
                    String.class,
                    "stun.cloudflare.com:3478",
                    "STUNサーバ2のアドレス (host:port)");

    /** STUNチェックのタイムアウト時間. */
    public static final ConfigItem<String> CHECK_TIMEOUT =
            new ConfigItem<>(
                    "CHECK_TIMEOUT",
                    ConfigType.COMMON,
                    String.class,
                    "5s",
                    "STUNチェックのタイムアウト時間. 1以上の整数と単位 (ms, s, m, h). 例: 5s");

    /** HELLOパケットのタイムアウト時間. */
    public static final ConfigItem<String> HELLO_TIMEOUT =
            new ConfigItem<>(
                    "HELLO_TIMEOUT",
                    ConfigType.COMMON,
                    String.class,
                    "5s",
                    "HELLOパケットのタイムアウト時間. 1以上の整数と単位 (ms, s, m, h). 例: 5s");

    /** HELLOパケットの送信回数. */
    public static final ConfigItem<Integer> HELLO_COUNT =
            new ConfigItem<>(
                    "HELLO_COUNT", ConfigType.COMMON, Integer.class, 3, "HELLOパケットの送信回数. 1以上の整数");

    /** 再送タイムアウト. */
    public static final ConfigItem<String> RETRANSMIT_TIMEOUT =
            new ConfigItem<>(
                    "RETRANSMIT_TIMEOUT",
                    ConfigType.COMMON,
                    String.class,
                    "1s",
                    "再送タイムアウト. 1以上の整数と単位 (ms, s, m, h). 例: 1s");

    /** DATAを受信してからACKパケットを送るまでの待ち時間. */
    public static final ConfigItem<String> ACK_DELAY =
            new ConfigItem<>(
                    "ACK_DELAY",
                    ConfigType.COMMON,
                    String.class,
                    "100ms",
                    "DATAを受信してからACKパケットを送るまでの待ち時間. 1以上の整数と単位 (ms, s, m, h). 例: 100ms");

    /** サーバのLANのIPアドレス.空のときは自動で取得する. */
    public static final ConfigItem<String> SERVER_IP =
            new ConfigItem<>(
                    "SERVER_IP",
                    ConfigType.SERVER,
                    String.class,
                    "",
                    "サーバのLANのIPv4アドレス. 空のときは自動で取得する");

    /** serverinfoを更新する間隔. */
    public static final ConfigItem<String> SERVERINFO_INTERVAL =
            new ConfigItem<>(
                    "SERVERINFO_INTERVAL",
                    ConfigType.SERVER,
                    String.class,
                    "10m",
                    "サーバの情報 (アドレスとMOTD) を更新する間隔. 1以上の整数と単位 (ms, s, m, h). 例: 10m");

    /** UDP hole punchingに使うUDPのポート. */
    public static final ConfigItem<Integer> SUG_PORT =
            new ConfigItem<>(
                    "SUG_PORT",
                    ConfigType.SERVER,
                    Integer.class,
                    8080,
                    "UDP hole punchingに使うUDPのポート. 1から65535");

    /** HTTPを待ち受けるlocalhostのTCPのポート. */
    public static final ConfigItem<Integer> HTTP_PORT =
            new ConfigItem<>(
                    "HTTP_PORT",
                    ConfigType.SERVER,
                    Integer.class,
                    8080,
                    "HTTPを待ち受ける127.0.0.1のTCPのポート. 1から65535");

    /** サーバを公開する方法. */
    public static final ConfigItem<String> MODE =
            new ConfigItem<>(
                    "MODE",
                    ConfigType.SERVER,
                    String.class,
                    "SRV_US",
                    "SRV_USかHTTP. SRV_USはsrv.usを通してhttpsで公開する. HTTPは自分で用意したトンネルで公開する");

    /** SRV_USモードで使うSSHの秘密鍵のファイル. 空のときは作って書き込む. */
    public static final ConfigItem<String> KEY =
            new ConfigItem<>(
                    "KEY",
                    ConfigType.SERVER,
                    String.class,
                    "",
                    "SRV_USモードで使うSSHの秘密鍵のファイル. パスワード付きの鍵は使えない."
                            + " 空のときは作り, ここに書く. 相対パスはサーバのディレクトリから. 区切りは /."
                            + " 例: ./config/ServerUnneedGlobalIP/ed25519");

    /** KEYの公開鍵を登録したGitHubかGitLabのユーザー名. */
    public static final ConfigItem<String> GITHUBLAB_USER =
            new ConfigItem<>(
                    "GITHUBLAB_USER",
                    ConfigType.SERVER,
                    String.class,
                    "",
                    "KEYの公開鍵を登録したGitHubかGitLabのユーザー名. <ユーザー名>.gh.srv.us か"
                            + " <ユーザー名>-1.gl.srv.us でも公開される. 空でもよい");

    /** 自動で作る鍵の種類. */
    public static final ConfigItem<String> GENERATE_KEY_TYPE =
            new ConfigItem<>(
                    "GENERATE_KEY_TYPE",
                    ConfigType.SERVER,
                    String.class,
                    "ED25519",
                    "KEYが空のときに作る鍵の種類. ED25519, ECDSA, RSA");

    /** 全項目. */
    private static final List<ConfigItem<?>> ALL =
            List.of(
                    STUN1,
                    STUN2,
                    CHECK_TIMEOUT,
                    HELLO_TIMEOUT,
                    HELLO_COUNT,
                    RETRANSMIT_TIMEOUT,
                    ACK_DELAY,
                    SERVER_IP,
                    SERVERINFO_INTERVAL,
                    SUG_PORT,
                    HTTP_PORT,
                    MODE,
                    KEY,
                    GITHUBLAB_USER,
                    GENERATE_KEY_TYPE);

    /** ファイル上の名前. */
    private final String name;

    /** 種類. */
    private final ConfigType type;

    /** ファイル上の型. */
    private final Class<T> valueType;

    /** デフォルトの値. */
    private final T defaultValue;

    /** 利用者向けの説明.1行. */
    private final String description;

    private ConfigItem(
            String name, ConfigType type, Class<T> valueType, T defaultValue, String description) {
        this.name = name;
        this.type = type;
        this.valueType = valueType;
        this.defaultValue = defaultValue;
        this.description = description;
    }

    /**
     * 全項目を返す.
     *
     * @return docsの表の順の全項目
     */
    public static List<ConfigItem<?>> all() {
        return ALL;
    }

    /**
     * ファイル上の名前を返す.
     *
     * @return 名前
     */
    public String name() {
        return name;
    }

    /**
     * 種類を返す.
     *
     * @return 種類
     */
    public ConfigType type() {
        return type;
    }

    /**
     * ファイル上の型を返す.
     *
     * @return StringかIntegerのクラス
     */
    Class<T> valueType() {
        return valueType;
    }

    /**
     * デフォルトの値を返す.
     *
     * @return デフォルトの値
     */
    public T defaultValue() {
        return defaultValue;
    }

    /**
     * 利用者向けの説明を返す.
     *
     * @return 1行の説明
     */
    public String description() {
        return description;
    }

    @Override
    public String toString() {
        return name;
    }
}
