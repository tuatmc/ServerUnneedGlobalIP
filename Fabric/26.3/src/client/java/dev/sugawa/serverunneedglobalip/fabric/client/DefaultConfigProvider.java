package dev.sugawa.serverunneedglobalip.fabric.client;

import dev.sugawa.serverunneedglobalip.core.config.ConfigItem;
import dev.sugawa.serverunneedglobalip.core.config.ConfigProvider;

/** すべての項目にデフォルトの値を返すConfigProvider. */
final class DefaultConfigProvider implements ConfigProvider {
    /** デフォルトの値を返す. */
    @Override
    public <T> T get(ConfigItem<T> item) {
        return item.defaultValue();
    }
}
