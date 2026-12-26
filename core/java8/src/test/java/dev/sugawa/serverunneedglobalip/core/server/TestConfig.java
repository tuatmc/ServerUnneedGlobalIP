package dev.sugawa.serverunneedglobalip.core.server;

import dev.sugawa.serverunneedglobalip.core.SugException;
import dev.sugawa.serverunneedglobalip.core.config.ConfigItem;
import dev.sugawa.serverunneedglobalip.core.config.ConfigProvider;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Config that returns only the given values. */
final class TestConfig implements ConfigProvider {
    private final Map<ConfigItem<?>, Object> values = new ConcurrentHashMap<>();

    boolean readOnly;

    <T> TestConfig with(ConfigItem<T> item, T value) {
        values.put(item, value);
        return this;
    }

    @Override
    @SuppressWarnings("unchecked")
    public <T> T get(ConfigItem<T> item) {
        return (T) values.get(item);
    }

    @Override
    public <T> void save(ConfigItem<T> item, T value) throws SugException {
        if (readOnly) {
            throw new SugException("read only");
        }
        with(item, value);
    }
}
