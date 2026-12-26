package dev.sugawa.serverunneedglobalip.minecraft.config;

import dev.sugawa.serverunneedglobalip.core.config.ConfigItem;
import dev.sugawa.serverunneedglobalip.core.config.ConfigProvider;

/** ConfigProvider that returns the default value for every config item. */
public final class DefaultConfigProvider implements ConfigProvider {
    /** Returns the default value. */
    @Override
    public <T> T get(ConfigItem<T> item) {
        return item.defaultValue();
    }
}
