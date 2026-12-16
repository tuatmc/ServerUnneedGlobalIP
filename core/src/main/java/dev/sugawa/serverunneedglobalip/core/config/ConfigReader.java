package dev.sugawa.serverunneedglobalip.core.config;

import java.time.Duration;
import java.time.temporal.ChronoUnit;
import java.util.Arrays;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** ConfigProviderから値を取り出して検証する. */
final class ConfigReader {
    /** 時間の書式. */
    private static final Pattern DURATION = Pattern.compile("(\\d+)(ms|s|m|h)");

    /** 時間の単位. */
    private static final Map<String, ChronoUnit> UNITS =
            Map.of(
                    "ms",
                    ChronoUnit.MILLIS,
                    "s",
                    ChronoUnit.SECONDS,
                    "m",
                    ChronoUnit.MINUTES,
                    "h",
                    ChronoUnit.HOURS);

    /** host:portの書式. */
    private static final Pattern HOST_PORT = Pattern.compile("(\\S+):(\\d+)");

    /** IPv4アドレスの書式. */
    private static final Pattern IPV4 = Pattern.compile("(\\d{1,3})(\\.(\\d{1,3})){3}");

    /** ポートの最大値. */
    private static final int MAX_PORT = 65535;

    /** 値の取得元. */
    private final ConfigProvider provider;

    ConfigReader(ConfigProvider provider) {
        this.provider = provider;
    }

    /** 値を取り出す.無ければデフォルト. */
    <T> T read(ConfigItem<T> item) throws InvalidConfigException {
        Object raw = provider.get(item);
        if (raw == null) {
            return item.defaultValue();
        }
        if (!item.valueType().isInstance(raw)) {
            throw new InvalidConfigException(
                    item, raw, "expected " + item.valueType().getSimpleName());
        }
        return item.valueType().cast(raw);
    }

    /** host:port形式の値を返す. */
    String hostPort(ConfigItem<String> item) throws InvalidConfigException {
        String value = read(item);
        Matcher matcher = HOST_PORT.matcher(value);
        if (!matcher.matches() || !isPort(matcher.group(2))) {
            throw new InvalidConfigException(item, value, "expected host:port");
        }
        return value;
    }

    /** 正の時間を返す. */
    Duration duration(ConfigItem<String> item) throws InvalidConfigException {
        String value = read(item);
        Matcher matcher = DURATION.matcher(value);
        if (!matcher.matches()) {
            throw new InvalidConfigException(
                    item, value, "expected a number and a unit of ms, s, m or h");
        }
        Duration duration = toDuration(item, value, matcher);
        if (duration.isZero()) {
            throw new InvalidConfigException(item, value, "must be positive");
        }
        return duration;
    }

    /** 1以上65535以下のポートを返す. */
    int port(ConfigItem<Integer> item) throws InvalidConfigException {
        int value = read(item);
        if (value < 1 || value > MAX_PORT) {
            throw new InvalidConfigException(item, value, "must be 1 to " + MAX_PORT);
        }
        return value;
    }

    /** 正の整数を返す. */
    int positiveInt(ConfigItem<Integer> item) throws InvalidConfigException {
        int value = read(item);
        if (value < 1) {
            throw new InvalidConfigException(item, value, "must be positive");
        }
        return value;
    }

    /** IPv4アドレスか空の値を返す. */
    String ipv4OrEmpty(ConfigItem<String> item) throws InvalidConfigException {
        String value = read(item);
        if (!value.isEmpty() && !isIpv4(value)) {
            throw new InvalidConfigException(item, value, "expected an IPv4 address or empty");
        }
        return value;
    }

    /** 列挙の名前を, 大文字小文字を区別して読む. */
    <E extends Enum<E>> E oneOf(ConfigItem<String> item, Class<E> type)
            throws InvalidConfigException {
        String value = read(item);
        E[] constants = type.getEnumConstants();
        return Arrays.stream(constants)
                .filter(constant -> constant.name().equals(value))
                .findFirst()
                .orElseThrow(() ->
                        new InvalidConfigException(
                                item, value, "expected one of " + Arrays.toString(constants)));
    }

    /** 数値と単位をDurationにする. */
    private static Duration toDuration(ConfigItem<String> item, String value, Matcher matcher)
            throws InvalidConfigException {
        try {
            Duration duration =
                    Duration.of(Long.parseLong(matcher.group(1)), UNITS.get(matcher.group(2)));
            duration.toNanos();
            return duration;
        } catch (ArithmeticException | NumberFormatException e) {
            throw new InvalidConfigException(item, value, "too large");
        }
    }

    /** 数字列がポートの範囲か. */
    private static boolean isPort(String digits) {
        return digits.length() <= 5
                && Integer.parseInt(digits) >= 1
                && Integer.parseInt(digits) <= MAX_PORT;
    }

    /** 各部分が255以下か. */
    private static boolean isIpv4(String value) {
        if (!IPV4.matcher(value).matches()) {
            return false;
        }
        for (String part : value.split("\\.")) {
            if (Integer.parseInt(part) > 255) {
                return false;
            }
        }
        return true;
    }
}
