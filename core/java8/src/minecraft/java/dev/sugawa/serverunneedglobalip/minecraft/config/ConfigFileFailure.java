package dev.sugawa.serverunneedglobalip.minecraft.config;

import com.electronwill.nightconfig.core.io.ParsingException;
import java.util.regex.Pattern;

/** Text that says why a config file could not be read or written. */
public final class ConfigFileFailure {
    /** Long Base64 string that may be the content of a private key pasted into KEY. */
    private static final Pattern KEY_MATERIAL = Pattern.compile("[A-Za-z0-9+/=]{40,}");

    private ConfigFileFailure() {}

    /**
     * Returns the content of the cause if there is one, otherwise the exception message. A TOML
     * error message includes file content, so parts that may be a private key are omitted.
     *
     * @param e exception from Night Config or from reading or writing the file
     * @return text that can be logged
     */
    public static String reasonOf(Exception e) {
        if (e.getCause() != null) {
            return e.getCause().toString();
        }
        return e instanceof ParsingException
                ? KEY_MATERIAL.matcher(e.getMessage()).replaceAll("(omitted)")
                : e.getMessage();
    }
}
