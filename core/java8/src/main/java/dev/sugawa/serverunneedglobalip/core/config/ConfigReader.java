package dev.sugawa.serverunneedglobalip.core.config;

import java.time.Duration;
import java.time.temporal.ChronoUnit;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Takes values from ConfigProvider and validates them. */
final class ConfigReader {
    /** Format of a duration. */
    private static final Pattern DURATION = Pattern.compile("(\\d+)(ms|s|m|h)");

    /** Units of time. */
    private static final Map<String, ChronoUnit> UNITS = units();

    /** Format of host:port. */
    private static final Pattern HOST_PORT = Pattern.compile("(\\S+):(\\d+)");

    /** Format of an IPv4 address. */
    private static final Pattern IPV4 = Pattern.compile("(\\d{1,3})(\\.(\\d{1,3})){3}");

    /** Maximum port. */
    private static final int MAX_PORT = 65535;

    /** Source of the values. */
    private final ConfigProvider provider;

    ConfigReader(ConfigProvider provider) {
        this.provider = provider;
    }

    /** Creates the map of the units. */
    private static Map<String, ChronoUnit> units() {
        Map<String, ChronoUnit> units = new HashMap<>();
        units.put("ms", ChronoUnit.MILLIS);
        units.put("s", ChronoUnit.SECONDS);
        units.put("m", ChronoUnit.MINUTES);
        units.put("h", ChronoUnit.HOURS);
        return Collections.unmodifiableMap(units);
    }

    /** Returns the value, or the default if it is not set. */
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

    /** Returns a value in host:port format. */
    String hostPort(ConfigItem<String> item) throws InvalidConfigException {
        String value = read(item);
        Matcher matcher = HOST_PORT.matcher(value);
        if (!matcher.matches() || !isPort(matcher.group(2))) {
            throw new InvalidConfigException(item, value, "expected host:port");
        }
        return value;
    }

    /** Returns a positive duration. */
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

    /** Returns a port from 1 to 65535. */
    int port(ConfigItem<Integer> item) throws InvalidConfigException {
        int value = read(item);
        if (value < 1 || value > MAX_PORT) {
            throw new InvalidConfigException(item, value, "must be 1 to " + MAX_PORT);
        }
        return value;
    }

    /** Returns a positive integer. */
    int positiveInt(ConfigItem<Integer> item) throws InvalidConfigException {
        int value = read(item);
        if (value < 1) {
            throw new InvalidConfigException(item, value, "must be positive");
        }
        return value;
    }

    /** Returns an IPv4 address or an empty value. */
    String ipv4OrEmpty(ConfigItem<String> item) throws InvalidConfigException {
        String value = read(item);
        if (!value.isEmpty() && !isIpv4(value)) {
            throw new InvalidConfigException(item, value, "expected an IPv4 address or empty");
        }
        return value;
    }

    /** Reads the name of an enum constant. Case-sensitive. */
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

    /** Converts a number and a unit to a Duration. */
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

    /** Returns whether the digits are in the port range. */
    private static boolean isPort(String digits) {
        return digits.length() <= 5
                && Integer.parseInt(digits) >= 1
                && Integer.parseInt(digits) <= MAX_PORT;
    }

    /** Returns whether the value is in IPv4 format with each part at most 255. */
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
