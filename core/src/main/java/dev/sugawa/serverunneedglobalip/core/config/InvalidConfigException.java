package dev.sugawa.serverunneedglobalip.core.config;

import dev.sugawa.serverunneedglobalip.core.SugException;

/** Configの値が不正なときの例外. */
public class InvalidConfigException extends SugException {
    private static final long serialVersionUID = 1L;

    /**
     * 項目名と値を含むメッセージで作る.
     *
     * @param item 項目
     * @param value 不正な値
     * @param reason 理由
     */
    public InvalidConfigException(ConfigItem<?> item, Object value, String reason) {
        super(item.name() + " is invalid: '" + value + "' (" + reason + ")");
    }
}
