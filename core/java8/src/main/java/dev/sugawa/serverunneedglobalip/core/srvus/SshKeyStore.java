package dev.sugawa.serverunneedglobalip.core.srvus;

import dev.sugawa.serverunneedglobalip.core.config.SshKeyType;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * Store that reads the key that KEY in the config points to. If KEY is empty, uses the key in the
 * default location and creates it if it does not exist.
 */
public final class SshKeyStore {
    /**
     * Directory for generated keys, relative to the game directory. Always separated by slashes
     * because it is written to the TOML file.
     */
    static final String DEFAULT_DIRECTORY = "./config/ServerUnneedGlobalIP/";

    /** Base of relative paths. */
    private final Path gameDirectory;

    /**
     * Creates a store for the game directory.
     *
     * @param gameDirectory Minecraft game directory
     */
    public SshKeyStore(Path gameDirectory) {
        this.gameDirectory = gameDirectory.toAbsolutePath().normalize();
    }

    /**
     * Prepares the key used to connect. Does not overwrite an existing key.
     *
     * @param key KEY in the config. The default location if empty
     * @param typeToGenerate type of the key to use when KEY is empty
     * @return key
     * @throws SshKeyException if the key cannot be read or saved
     */
    public SshKey prepare(String key, SshKeyType typeToGenerate) throws SshKeyException {
        if (key.isEmpty()) {
            return prepareDefault(typeToGenerate);
        }
        requirePath(key);
        return load(resolve(key), Optional.empty());
    }

    /**
     * Rejects a KEY that contains the pasted private key itself. Treating it as a path would put it
     * in the log through the error message.
     */
    private static void requirePath(String key) throws SshKeyException {
        if (key.contains("\n") || key.contains("\r") || key.contains("PRIVATE KEY")) {
            throw new SshKeyException(
                    "Set KEY to the path of the private key file, not the contents of the key");
        }
    }

    /** Returns the key in the default location, creating it first if it does not exist. */
    private SshKey prepareDefault(SshKeyType type) throws SshKeyException {
        String key = defaultKey(type);
        Path file = resolve(key);
        if (!Files.exists(file, LinkOption.NOFOLLOW_LINKS)) {
            new SshKeyFile(file).create(type);
        }
        return load(file, Optional.of(key));
    }

    /**
     * Reads the key. Creates the public key file if it is missing for a key in the default
     * location.
     */
    private SshKey load(Path path, Optional<String> keyToSave) throws SshKeyException {
        SshKeyFile file = new SshKeyFile(path);
        byte[] privateKey = file.readPrivateKey();
        String publicKey = SshKeyPairs.publicKeyOf(privateKey, path);
        if (file.hasPublicKeyFile()) {
            file.requireSamePublicKey(publicKey);
        } else if (isDefault(path)) {
            file.writePublicKey(publicKey);
        }
        return new SshKey(privateKey, publicKey, keyToSave);
    }

    /** Converts KEY in the config to a path. */
    private Path resolve(String key) throws SshKeyException {
        try {
            return gameDirectory.resolve(key).normalize();
        } catch (InvalidPathException e) {
            throw new SshKeyException(
                    "KEY cannot be read as a path: "
                            + key
                            + ". Set KEY to the path of the private key file",
                    e);
        }
    }

    /** Returns whether the file is a key in the default location. */
    private boolean isDefault(Path file) {
        return Stream.of(SshKeyType.values())
                .map(type -> gameDirectory.resolve(defaultKey(type)).normalize())
                .anyMatch(file::equals);
    }

    /** Returns the KEY value that points to the key in the default location. */
    private static String defaultKey(SshKeyType type) {
        return DEFAULT_DIRECTORY + type.name().toLowerCase(Locale.ROOT);
    }
}
