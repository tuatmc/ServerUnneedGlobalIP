package dev.sugawa.serverunneedglobalip.core.config;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * Config item.
 *
 * @param <T> type in the file, String or Integer
 */
public final class ConfigItem<T> {
    /** Address of STUN server 1. */
    public static final ConfigItem<String> STUN1 =
            new ConfigItem<>(
                    "STUN1",
                    ConfigType.COMMON,
                    String.class,
                    "stun.l.google.com:19302",
                    "Address of STUN server 1 (host:port)");

    /** Address of STUN server 2. */
    public static final ConfigItem<String> STUN2 =
            new ConfigItem<>(
                    "STUN2",
                    ConfigType.COMMON,
                    String.class,
                    "stun.cloudflare.com:3478",
                    "Address of STUN server 2 (host:port)");

    /** Timeout of the STUN check. */
    public static final ConfigItem<String> CHECK_TIMEOUT =
            new ConfigItem<>(
                    "CHECK_TIMEOUT",
                    ConfigType.COMMON,
                    String.class,
                    "5s",
                    "Timeout of the STUN check."
                            + " An integer of 1 or more with a unit (ms, s, m, h). Example: 5s");

    /** Timeout of the HELLO packet. */
    public static final ConfigItem<String> HELLO_TIMEOUT =
            new ConfigItem<>(
                    "HELLO_TIMEOUT",
                    ConfigType.COMMON,
                    String.class,
                    "5s",
                    "Timeout of the HELLO packet."
                            + " An integer of 1 or more with a unit (ms, s, m, h). Example: 5s");

    /** Number of HELLO packets to send. */
    public static final ConfigItem<Integer> HELLO_COUNT =
            new ConfigItem<>(
                    "HELLO_COUNT",
                    ConfigType.COMMON,
                    Integer.class,
                    3,
                    "Number of HELLO packets to send. An integer of 1 or more");

    /** Retransmission timeout. */
    public static final ConfigItem<String> RETRANSMIT_TIMEOUT =
            new ConfigItem<>(
                    "RETRANSMIT_TIMEOUT",
                    ConfigType.COMMON,
                    String.class,
                    "1s",
                    "Retransmission timeout."
                            + " An integer of 1 or more with a unit (ms, s, m, h). Example: 1s");

    /** Wait from receiving DATA until sending an ACK packet. */
    public static final ConfigItem<String> ACK_DELAY =
            new ConfigItem<>(
                    "ACK_DELAY",
                    ConfigType.COMMON,
                    String.class,
                    "100ms",
                    "Wait from receiving DATA until sending an ACK packet."
                            + " An integer of 1 or more with a unit (ms, s, m, h). Example: 100ms");

    /** LAN IP address of the server. If empty, it is detected automatically. */
    public static final ConfigItem<String> SERVER_IP =
            new ConfigItem<>(
                    "SERVER_IP",
                    ConfigType.SERVER,
                    String.class,
                    "",
                    "LAN IPv4 address of the server. Leave empty to detect it automatically");

    /** Interval for updating the server info. */
    public static final ConfigItem<String> SERVERINFO_INTERVAL =
            new ConfigItem<>(
                    "SERVERINFO_INTERVAL",
                    ConfigType.SERVER,
                    String.class,
                    "10m",
                    "Interval for updating the addresses in the server info."
                            + " An integer of 1 or more with a unit (ms, s, m, h). Example: 10m");

    /** UDP port used for UDP hole punching. */
    public static final ConfigItem<Integer> SUG_PORT =
            new ConfigItem<>(
                    "SUG_PORT",
                    ConfigType.SERVER,
                    Integer.class,
                    8080,
                    "UDP port used for UDP hole punching. 1 to 65535");

    /** TCP port of localhost to listen on for HTTP. */
    public static final ConfigItem<Integer> HTTP_PORT =
            new ConfigItem<>(
                    "HTTP_PORT",
                    ConfigType.SERVER,
                    Integer.class,
                    8080,
                    "TCP port of 127.0.0.1 to listen on for HTTP. 1 to 65535");

    /** How to expose the server. */
    public static final ConfigItem<String> MODE =
            new ConfigItem<>(
                    "MODE",
                    ConfigType.SERVER,
                    String.class,
                    "SRV_US",
                    "SRV_US or HTTP. SRV_US exposes the server over https through srv.us."
                            + " HTTP exposes it through a tunnel that you set up yourself");

    /**
     * SSH private key file used in SRV_US mode. If empty, the key in the default location is used,
     * or created if there is none, and its path is written.
     */
    public static final ConfigItem<String> KEY =
            new ConfigItem<>(
                    "KEY",
                    ConfigType.SERVER,
                    String.class,
                    "",
                    "SSH private key file used in SRV_US mode."
                            + " Keys with a passphrase cannot be used."
                            + " Leave empty to use the key in ./config/ServerUnneedGlobalIP/"
                            + " (created if there is none) and have its path written here."
                            + " Relative paths start from the server directory."
                            + " Use / as the separator."
                            + " Example: ./config/ServerUnneedGlobalIP/ecdsa");

    /** GitHub or GitLab user name where the public key of KEY is registered. */
    public static final ConfigItem<String> GITHUBLAB_USER =
            new ConfigItem<>(
                    "GITHUBLAB_USER",
                    ConfigType.SERVER,
                    String.class,
                    "",
                    "GitHub or GitLab user name where the public key of KEY is registered."
                            + " The server is then also exposed at <user name>.gh.srv.us or"
                            + " <user name>-1.gl.srv.us. May be empty");

    /** Type of the key to use when KEY is empty. */
    public static final ConfigItem<String> GENERATE_KEY_TYPE =
            new ConfigItem<>(
                    "GENERATE_KEY_TYPE",
                    ConfigType.SERVER,
                    String.class,
                    "ECDSA",
                    "Type of the key to use when KEY is empty (created if there is none)."
                            + " ED25519, ECDSA or RSA. ED25519 needs Java 15 or later");

    /** All items. */
    private static final List<ConfigItem<?>> ALL =
            Collections.unmodifiableList(
                    Arrays.asList(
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
                            GENERATE_KEY_TYPE));

    /** Name in the file. */
    private final String name;

    /** Config type. */
    private final ConfigType type;

    /** Type in the file. */
    private final Class<T> valueType;

    /** Default value. */
    private final T defaultValue;

    /** Description for users, on one line. */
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
     * Returns all items.
     *
     * @return all items in the order of the table in docs
     */
    public static List<ConfigItem<?>> all() {
        return ALL;
    }

    /**
     * Returns the name in the file.
     *
     * @return name
     */
    public String name() {
        return name;
    }

    /**
     * Returns the config type.
     *
     * @return config type
     */
    public ConfigType type() {
        return type;
    }

    /**
     * Returns the type in the file.
     *
     * @return class of String or Integer
     */
    Class<T> valueType() {
        return valueType;
    }

    /**
     * Returns the default value.
     *
     * @return default value
     */
    public T defaultValue() {
        return defaultValue;
    }

    /**
     * Returns the description for users.
     *
     * @return description on one line
     */
    public String description() {
        return description;
    }

    @Override
    public String toString() {
        return name;
    }
}
