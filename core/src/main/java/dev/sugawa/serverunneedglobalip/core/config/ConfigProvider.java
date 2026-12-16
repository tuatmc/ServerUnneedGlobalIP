package dev.sugawa.serverunneedglobalip.core.config;

import dev.sugawa.serverunneedglobalip.core.SugException;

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

    /**
     * 項目の値を設定ファイルに書く. 他の項目とコメントは残す. 書けない取得元は常に例外を投げる.
     *
     * @param item 項目
     * @param value 書く値
     * @param <T> ファイル上の型
     * @throws SugException 書けないとき
     */
    default <T> void save(ConfigItem<T> item, T value) throws SugException {
        throw new SugException("No config file to write " + item.name() + " to");
    }
}
