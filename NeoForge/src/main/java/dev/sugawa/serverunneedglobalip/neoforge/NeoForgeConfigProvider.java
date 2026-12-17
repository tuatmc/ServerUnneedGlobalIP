package dev.sugawa.serverunneedglobalip.neoforge;

import com.electronwill.nightconfig.core.file.FileWatcher;
import com.electronwill.nightconfig.core.io.ParsingException;
import com.electronwill.nightconfig.toml.TomlParser;
import dev.sugawa.serverunneedglobalip.core.SugException;
import dev.sugawa.serverunneedglobalip.core.config.ConfigItem;
import dev.sugawa.serverunneedglobalip.core.config.ConfigProvider;
import dev.sugawa.serverunneedglobalip.core.config.ConfigType;
import dev.sugawa.serverunneedglobalip.minecraft.config.ConfigFileFailure;
import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.common.ModConfigSpec;

/** NeoForgeの標準のConfigで読んだ値を返すConfigProvider. 参加先のサーバがNeoForgeの側の値を変えても, 読んだときの値を使う. */
public final class NeoForgeConfigProvider implements ConfigProvider {
    /** Fabric用のjarが作るファイルと同じ見た目にする. */
    private static final String COMMENT_PREFIX = " ";

    /** 読んだ値. */
    private final Map<ConfigItem<?>, Object> values = new HashMap<>();

    private NeoForgeConfigProvider() {}

    /** ファイルを読まず, すべての項目をデフォルトの値にする. */
    public static NeoForgeConfigProvider defaults() {
        return new NeoForgeConfigProvider();
    }

    /**
     * 種類のtomlファイルをconfigディレクトリから読む. 無いファイルはNeoForgeが作り, 欠けた項目はこのModが先に補う.
     *
     * @param container このMod
     * @param types 読む種類. サーバはCOMMONとSERVER, クライアントはCOMMON
     * @return 読んだ値を返すConfigProvider
     * @throws SugException tomlとして読めないとき. ファイルは書き換えない
     */
    public static NeoForgeConfigProvider load(ModContainer container, ConfigType... types)
            throws SugException {
        NeoForgeConfigProvider provider = new NeoForgeConfigProvider();
        for (ConfigType type : types) {
            provider.read(container, type);
        }
        return provider;
    }

    /**
     * 項目の値を返す.
     *
     * @param item 項目
     * @param <T> ファイル上の型
     * @return ファイルの値. 種類を読んでいなければnull
     */
    @Override
    @SuppressWarnings("unchecked")
    public <T> T get(ConfigItem<T> item) {
        return (T) values.get(item);
    }

    /**
     * 項目の値を, 項目の種類のファイルに書く. 読み込み後の値は変えない.
     *
     * @param item 項目
     * @param value 書く値
     * @param <T> ファイル上の型
     * @throws SugException tomlとして読めないか, 書けないとき
     */
    @Override
    public <T> void save(ConfigItem<T> item, T value) throws SugException {
        Path file = FMLPaths.CONFIGDIR.get().resolve(fileName(SugMod.MOD_ID, item.type()));
        NeoForgeConfigFile.save(file, item.name(), value);
    }

    /** 1つのファイルを読む. 読めないファイルと動作中に編集されたファイルを, NeoForgeに作り直させない. 補うときは権限を残す. */
    private void read(ModContainer container, ConfigType type) throws SugException {
        String name = fileName(container.getModId(), type);
        Path file = FMLPaths.CONFIGDIR.get().resolve(name);
        checkReadable(file);

        Map<ConfigItem<?>, ModConfigSpec.ConfigValue<?>> defined = new HashMap<>();
        ModConfigSpec spec = define(type, defined);
        NeoForgeConfigFile.correct(spec, file);
        // NeoForgeのサーバ用の種類は, LANのIPなどを参加者に送るので使わない
        container.registerConfig(ModConfig.Type.STARTUP, spec, name);
        // removeWatchは, 同じディレクトリの他のModのファイルの監視まで止めることがある
        FileWatcher.defaultInstance().setWatch(file, () -> {});
        defined.forEach((item, value) -> values.put(item, value.get()));
    }

    /** ファイルがあれば, tomlとして読めることを確かめる. */
    private static void checkReadable(Path file) throws SugException {
        if (Files.notExists(file)) {
            return;
        }
        try (Reader reader = Files.newBufferedReader(file)) {
            new TomlParser().parse(reader);
        } catch (IOException | ParsingException e) {
            throw new SugException(
                    file
                            + " could not be read as TOML (UTF-8 without BOM): "
                            + ConfigFileFailure.reasonOf(e),
                    e);
        }
    }

    /** 種類の項目を, デフォルトの値と説明を付けて定義する. */
    private static ModConfigSpec define(
            ConfigType type, Map<ConfigItem<?>, ModConfigSpec.ConfigValue<?>> defined) {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
        ConfigItem.all().stream()
                .filter(item -> item.type() == type)
                .forEach(item -> defined.put(item, define(builder, item)));
        return builder.build();
    }

    /** 1つの項目を定義する. 型の誤りは, NeoForgeに黙って直させず, 項目名付きのエラーにするためcoreに渡す. */
    private static ModConfigSpec.ConfigValue<?> define(
            ModConfigSpec.Builder builder, ConfigItem<?> item) {
        return builder.comment(COMMENT_PREFIX + item.description())
                .define(item.name(), item.defaultValue(), Objects::nonNull);
    }

    /** Fabric用と同じファイル名を返す. */
    private static String fileName(String modId, ConfigType type) {
        return modId + "-" + type.name().toLowerCase(Locale.ROOT) + ".toml";
    }
}
