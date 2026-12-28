package dev.sugawa.serverunneedglobalip.core.config;

import dev.sugawa.serverunneedglobalip.core.SugException;

/** Thrown when a config value is invalid. */
public class InvalidConfigException extends SugException {
    private static final long serialVersionUID = 1L;

    /**
     * Creates the exception with a message that contains the item name and the value.
     *
     * @param item config item
     * @param value invalid value
     * @param reason reason
     */
    public InvalidConfigException(ConfigItem<?> item, Object value, String reason) {
        super(item.name() + " is invalid: '" + value + "' (" + reason + ")");
    }
}
