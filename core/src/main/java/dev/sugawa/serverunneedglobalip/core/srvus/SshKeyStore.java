package dev.sugawa.serverunneedglobalip.core.srvus;

import dev.sugawa.serverunneedglobalip.core.config.SshKeyType;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Optional;
import java.util.stream.Stream;

/** 設定のKEYの鍵を読む. KEYが空なら既定の場所の鍵を使い, 無ければ作る. */
public final class SshKeyStore {
    /** 作った鍵を置くディレクトリ. ゲームディレクトリからの相対パス. tomlに書くので区切りは常に/にする. */
    static final String DEFAULT_DIRECTORY = "./config/ServerUnneedGlobalIP/";

    /** 相対パスの基準. */
    private final Path gameDirectory;

    /**
     * ゲームディレクトリを指定して作る.
     *
     * @param gameDirectory Minecraftのゲームディレクトリ
     */
    public SshKeyStore(Path gameDirectory) {
        this.gameDirectory = gameDirectory.toAbsolutePath().normalize();
    }

    /**
     * 接続に使う鍵を用意する. 既にある鍵は上書きしない.
     *
     * @param key 設定のKEY. 空なら既定の場所
     * @param typeToGenerate KEYが空のときに使う鍵の種類
     * @return 鍵
     * @throws SshKeyException 読めないか, 保存できないとき
     */
    public SshKey prepare(String key, SshKeyType typeToGenerate) throws SshKeyException {
        if (key.isEmpty()) {
            return prepareDefault(typeToGenerate);
        }
        requirePath(key);
        return load(resolve(key), Optional.empty());
    }

    /** 秘密鍵の中身を貼ったKEYを断る. パスとして扱うと, エラーの文を通してログに出る. */
    private static void requirePath(String key) throws SshKeyException {
        if (key.contains("\n") || key.contains("\r") || key.contains("PRIVATE KEY")) {
            throw new SshKeyException(
                    "Set KEY to the path of the private key file, not the contents of the key");
        }
    }

    /** 既定の場所の鍵を返す. 無ければ先に作る. */
    private SshKey prepareDefault(SshKeyType type) throws SshKeyException {
        String key = defaultKey(type);
        Path file = resolve(key);
        if (!Files.exists(file, LinkOption.NOFOLLOW_LINKS)) {
            new SshKeyFile(file).create(type);
        }
        return load(file, Optional.of(key));
    }

    /** 鍵を読む. 既定の場所の鍵に公開鍵のファイルが無ければ作る. */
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

    /** 設定のKEYをパスにする. */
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

    /** 既定の場所の鍵か. */
    private boolean isDefault(Path file) {
        return Stream.of(SshKeyType.values())
                .map(type -> gameDirectory.resolve(defaultKey(type)).normalize())
                .anyMatch(file::equals);
    }

    /** 既定の場所の鍵を指すKEYの値. */
    private static String defaultKey(SshKeyType type) {
        return DEFAULT_DIRECTORY + type.name().toLowerCase(Locale.ROOT);
    }
}
