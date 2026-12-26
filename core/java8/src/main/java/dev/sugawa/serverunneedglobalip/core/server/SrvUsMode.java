package dev.sugawa.serverunneedglobalip.core.server;

import dev.sugawa.serverunneedglobalip.core.SugException;
import dev.sugawa.serverunneedglobalip.core.config.ConfigItem;
import dev.sugawa.serverunneedglobalip.core.config.ConfigProvider;
import dev.sugawa.serverunneedglobalip.core.config.SrvUsConfig;
import dev.sugawa.serverunneedglobalip.core.srvus.SrvUsListener;
import dev.sugawa.serverunneedglobalip.core.srvus.SshKey;
import dev.sugawa.serverunneedglobalip.core.srvus.SshKeyStore;
import java.io.Closeable;
import java.nio.file.Path;

/** Work done only in SRV_US mode. Prepares the key and exposes the HTTP listener through srv.us. */
final class SrvUsMode {
    /** Minecraft game directory. */
    private final Path gameDirectory;

    /** Config to write the path of the generated key to. */
    private final ConfigProvider config;

    /** How to start the tunnel. */
    private final TunnelOpener opener;

    /** Receives the notifications. */
    private final SugServerListener listener;

    SrvUsMode(
            Path gameDirectory,
            ConfigProvider config,
            TunnelOpener opener,
            SugServerListener listener) {
        this.gameDirectory = gameDirectory;
        this.config = config;
        this.opener = opener;
        this.listener = listener;
    }

    /**
     * Generates the key if there is none, and starts the tunnel. Does not wait until it is
     * connected.
     */
    Closeable start(SrvUsConfig settings, int httpPort) throws SugException {
        SshKey key =
                new SshKeyStore(gameDirectory).prepare(settings.key(), settings.typeToGenerate());
        key.keyToSave().ifPresent(this::saveKey);
        return opener.open(
                gameDirectory,
                key,
                settings.user(),
                httpPort,
                tunnelListener(settings.user(), key.keyToSave().orElse(settings.key())));
    }

    /**
     * Writes the path to KEY in the config. Continues even if this fails, because the next start
     * uses the key in the default location.
     */
    private void saveKey(String key) {
        try {
            config.save(ConfigItem.KEY, key);
        } catch (SugException e) {
            listener.onKeySaveFailed(key, e);
        }
    }

    /**
     * Returns the listener for the tunnel. Only if a user name is configured, it checks whether an
     * address with that name was assigned.
     */
    private SrvUsListener tunnelListener(String user, String key) {
        return user.isEmpty() ? listener : new UserNameCheck(listener, user, key);
    }
}
