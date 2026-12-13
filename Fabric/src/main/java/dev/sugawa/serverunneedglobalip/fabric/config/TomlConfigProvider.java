package dev.sugawa.serverunneedglobalip.fabric.config;

import dev.sugawa.serverunneedglobalip.core.SugException;
import dev.sugawa.serverunneedglobalip.core.config.ConfigItem;
import dev.sugawa.serverunneedglobalip.core.config.ConfigProvider;
import dev.sugawa.serverunneedglobalip.core.config.ConfigType;
import java.nio.file.Path;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** 種類ごとのtomlファイルから値を返すConfigProvider. */
public final class TomlConfigProvider implements ConfigProvider {
    /** 読み込んだ種類のファイル. */
    private final Map<ConfigType, TomlConfigFile> files;

    private TomlConfigProvider(Map<ConfigType, TomlConfigFile> files) {
        this.files = files;
    }

    /**
     * 種類のtomlファイルを読む.項目の無い種類は読まず, ファイルも作らない.
     *
     * @param directory Configのディレクトリ
     * @param modId ファイル名の先頭に使うModID
     * @param types 読む種類
     * @return 読んだ値を返すConfigProvider
     * @throws ConfigFileException ファイルを読めないとき
     */
    public static TomlConfigProvider load(Path directory, String modId, ConfigType... types)
            throws ConfigFileException {
        Map<ConfigType, TomlConfigFile> files = new EnumMap<>(ConfigType.class);
        for (ConfigType type : types) {
            List<ConfigItem<?>> items = itemsOf(type);
            if (!items.isEmpty()) {
                Path file = directory.resolve(fileName(modId, type));
                files.put(type, TomlConfigFile.load(file, items));
            }
        }
        return new TomlConfigProvider(files);
    }

    /**
     * 項目の値を返す.
     *
     * @param item 項目
     * @param <T> ファイル上の型
     * @return ファイルの値.種類を読んでいなければnull
     */
    @Override
    @SuppressWarnings("unchecked")
    public <T> T get(ConfigItem<T> item) {
        TomlConfigFile file = files.get(item.type());
        return file == null ? null : (T) file.get(item.name());
    }

    /**
     * 項目の値を, 項目の種類のファイルに書く.
     *
     * @param item 項目
     * @param value 書く値
     * @param <T> ファイル上の型
     * @throws SugException ファイルを読めないか, 書けないとき
     */
    @Override
    public <T> void save(ConfigItem<T> item, T value) throws SugException {
        files.get(item.type()).save(item.name(), value);
    }

    /** 種類の項目を返す. */
    private static List<ConfigItem<?>> itemsOf(ConfigType type) {
        return ConfigItem.all().stream().filter(item -> item.type() == type).toList();
    }

    /** Forge系と同じ,ModIDと種類を含むファイル名を返す. */
    private static String fileName(String modId, ConfigType type) {
        return modId + "-" + type.name().toLowerCase(Locale.ROOT) + ".toml";
    }
}
