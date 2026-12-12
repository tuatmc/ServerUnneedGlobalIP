package dev.sugawa.serverunneedglobalip.neoforge;

import dev.sugawa.serverunneedglobalip.core.config.ConfigItem;
import dev.sugawa.serverunneedglobalip.core.config.ConfigProvider;
import dev.sugawa.serverunneedglobalip.core.config.ConfigType;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.ModConfigSpec;

/** NeoForgeの標準のConfigから値を返すConfigProvider. */
public final class NeoForgeConfigProvider implements ConfigProvider {
    /** Fabric版が作るファイルと同じ見た目にする. */
    private static final String COMMENT_PREFIX = " ";

    /** 読み込んだ項目の値. */
    private final Map<ConfigItem<?>, ModConfigSpec.ConfigValue<?>> values = new HashMap<>();

    private NeoForgeConfigProvider() {}

    /**
     * 種類のtomlファイルをconfigディレクトリから読む. 無いファイルと欠けた項目はNeoForgeが補う.
     *
     * @param container このMod
     * @param types 読む種類. サーバはCOMMONとSERVER, クライアントはCOMMON
     * @return 読んだ値を返すConfigProvider
     */
    public static NeoForgeConfigProvider load(ModContainer container, ConfigType... types) {
        NeoForgeConfigProvider provider = new NeoForgeConfigProvider();
        for (ConfigType type : types) {
            // NeoForgeのサーバ用の種類は, TOPICやLANのIPを参加者に送るので使わない
            container.registerConfig(
                    ModConfig.Type.STARTUP,
                    provider.define(type),
                    fileName(container.getModId(), type));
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
        ModConfigSpec.ConfigValue<?> value = values.get(item);
        return value == null ? null : (T) value.get();
    }

    /** 種類の項目を, デフォルトの値と説明を付けて定義する. */
    private ModConfigSpec define(ConfigType type) {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
        ConfigItem.all().stream()
                .filter(item -> item.type() == type)
                .forEach(item -> values.put(item, define(builder, item)));
        return builder.build();
    }

    /** 1つの項目を定義する. 型の誤りは, NeoForgeに黙って直させず, 項目名付きのエラーにするためcoreに渡す. */
    private static ModConfigSpec.ConfigValue<?> define(
            ModConfigSpec.Builder builder, ConfigItem<?> item) {
        return builder.comment(COMMENT_PREFIX + item.description())
                .define(item.name(), item.defaultValue(), Objects::nonNull);
    }

    /** Fabric版と同じファイル名を返す. */
    private static String fileName(String modId, ConfigType type) {
        return modId + "-" + type.name().toLowerCase(Locale.ROOT) + ".toml";
    }
}
