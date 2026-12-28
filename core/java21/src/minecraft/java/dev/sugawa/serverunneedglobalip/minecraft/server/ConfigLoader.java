package dev.sugawa.serverunneedglobalip.minecraft.server;

import dev.sugawa.serverunneedglobalip.core.SugException;
import dev.sugawa.serverunneedglobalip.core.config.ConfigProvider;

/** Loads the server config. Implemented for each runtime. */
@FunctionalInterface
public interface ConfigLoader {
    /** Reads the config files. Throws SugException if they cannot be read. */
    ConfigProvider load() throws SugException;
}
