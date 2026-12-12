package dev.sugawa.serverunneedglobalip.fabric.config;

import dev.sugawa.serverunneedglobalip.core.SugException;
import java.nio.file.Path;

/** Configのファイルを読めないときの例外. */
public class ConfigFileException extends SugException {
    private static final long serialVersionUID = 1L;

    /**
     * ファイルと理由を含むメッセージで作る.
     *
     * @param file 読めないファイル
     * @param reason 理由
     * @param cause 原因
     */
    public ConfigFileException(Path file, String reason, Throwable cause) {
        super(
                file
                        + " could not be read: "
                        + reason
                        + ". Fix the file (save it as UTF-8 without BOM) or delete it to create"
                        + " a new one with the defaults.",
                cause);
    }
}
