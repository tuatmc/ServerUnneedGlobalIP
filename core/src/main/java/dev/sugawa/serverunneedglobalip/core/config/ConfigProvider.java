package dev.sugawa.serverunneedglobalip.core.config;

import dev.sugawa.serverunneedglobalip.core.SugException;

/** Source of the config, implemented by each runtime. */
public interface ConfigProvider {

    /**
     * Returns the value of a config item.
     *
     * @param item config item
     * @param <T> type in the file
     * @return value, or null if it is not set
     */
    <T> T get(ConfigItem<T> item);

    /**
     * Writes the value of a config item to the config file. Keeps the other items and the comments.
     * A source that cannot write always throws an exception.
     *
     * @param item config item
     * @param value value to write
     * @param <T> type in the file
     * @throws SugException if the value cannot be written
     */
    default <T> void save(ConfigItem<T> item, T value) throws SugException {
        throw new SugException("No config file to write " + item.name() + " to");
    }
}
