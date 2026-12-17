package dev.sugawa.serverunneedglobalip.forge;

import com.electronwill.nightconfig.core.file.CommentedFileConfig;
import dev.sugawa.serverunneedglobalip.core.SugException;
import dev.sugawa.serverunneedglobalip.core.config.ConfigItem;
import dev.sugawa.serverunneedglobalip.core.config.ConfigProvider;
import dev.sugawa.serverunneedglobalip.core.config.ConfigType;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.fml.loading.FMLPaths;

/**
 * Forgeの標準のConfigの定義で読んだ値を返すConfigProvider. Forgeの管理には登録しないので, 動作中の編集での読み直しと書き戻し,
 * 参加先のサーバからの上書きを受けない.
 */
public final class ForgeConfigProvider implements ConfigProvider {
    /** Fabric用のjarが作るファイルと同じ見た目にする. */
    private static final String COMMENT_PREFIX = " ";

    /** 読んだ値. */
    private final Map<ConfigItem<?>, Object> values = new HashMap<>();

    private ForgeConfigProvider() {}

    /** ファイルを読まず, すべての項目をデフォルトの値にする. */
    public static ForgeConfigProvider defaults() {
        return new ForgeConfigProvider();
    }

    /**
     * 種類のtomlファイルをconfigディレクトリから読む. 無いファイルと欠けた項目はForgeConfigSpecが補う.
     *
     * @param types 読む種類. サーバはCOMMONとSERVER, クライアントはCOMMON
     * @return 読んだ値を返すConfigProvider
     * @throws SugException tomlとして読めないとき. ファイルは書き換えない
     */
    public static ForgeConfigProvider load(ConfigType... types) throws SugException {
        ForgeConfigProvider provider = new ForgeConfigProvider();
        for (ConfigType type : types) {
            provider.read(type);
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
     * 項目の値を, 項目の種類のファイルに書く.
     *
     * @param item 項目
     * @param value 書く値
     * @param <T> ファイル上の型
     * @throws SugException tomlとして読めないか, 書けないとき
     */
    @Override
    public <T> void save(ConfigItem<T> item, T value) throws SugException {
        ForgeConfigFile.save(fileOf(item.type()), item.name(), value);
    }

    /** 1つのファイルを読み, 値を取り出す. */
    private void read(ConfigType type) throws SugException {
        Path file = fileOf(type);
        Map<ConfigItem<?>, ForgeConfigSpec.ConfigValue<?>> defined = new HashMap<>();
        ForgeConfigSpec spec = define(type, defined);
        try (CommentedFileConfig config = ForgeConfigFile.read(file)) {
            ForgeConfigFile.correct(spec, config);
            defined.forEach((item, value) -> values.put(item, value.get()));
        }
    }

    /** 種類の項目を, デフォルトの値と説明を付けて定義する. */
    private static ForgeConfigSpec define(
            ConfigType type, Map<ConfigItem<?>, ForgeConfigSpec.ConfigValue<?>> defined) {
        ForgeConfigSpec.Builder builder = new ForgeConfigSpec.Builder();
        ConfigItem.all().stream()
                .filter(item -> item.type() == type)
                .forEach(item -> defined.put(item, define(builder, item)));
        return builder.build();
    }

    /** 1つの項目を定義する. 型の誤りは, Forgeに黙って直させず, 項目名付きのエラーにするためcoreに渡す. */
    private static ForgeConfigSpec.ConfigValue<?> define(
            ForgeConfigSpec.Builder builder, ConfigItem<?> item) {
        return builder.comment(COMMENT_PREFIX + item.description())
                .define(item.name(), item.defaultValue(), Objects::nonNull);
    }

    /** configディレクトリにある種類のファイルを返す. */
    private static Path fileOf(ConfigType type) {
        return FMLPaths.CONFIGDIR.get().resolve(fileName(type));
    }

    /** Fabric用, NeoForge用と同じファイル名を返す. */
    private static String fileName(ConfigType type) {
        return SugMod.MOD_ID + "-" + type.name().toLowerCase(Locale.ROOT) + ".toml";
    }
}
