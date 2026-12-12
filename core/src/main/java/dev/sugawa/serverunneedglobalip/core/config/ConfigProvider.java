package dev.sugawa.serverunneedglobalip.core.config;

/** ランタイムが実装するConfigの取得元. */
public interface ConfigProvider {

    /**
     * 項目の値を返す.
     *
     * @param item 項目
     * @param <T> ファイル上の型
     * @return 値.設定が無ければnull
     */
    <T> T get(ConfigItem<T> item);
}
