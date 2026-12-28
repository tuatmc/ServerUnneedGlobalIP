package dev.sugawa.serverunneedglobalip.minecraft.config;

import dev.sugawa.serverunneedglobalip.core.SugException;
import java.nio.file.Path;

/** Thrown when a config file cannot be read. */
public class ConfigFileException extends SugException {
    private static final long serialVersionUID = 1L;

    /**
     * Creates the exception with a message that contains the file and the reason.
     *
     * @param file file that cannot be read
     * @param reason reason
     * @param cause cause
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
