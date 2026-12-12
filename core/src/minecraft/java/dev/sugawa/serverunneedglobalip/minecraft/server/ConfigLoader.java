package dev.sugawa.serverunneedglobalip.minecraft.server;

import dev.sugawa.serverunneedglobalip.core.SugException;
import dev.sugawa.serverunneedglobalip.core.config.ConfigProvider;

/** ランタイムごとの, サーバの設定の読み込み. */
@FunctionalInterface
public interface ConfigLoader {
    /** 設定ファイルを読む. 読めなければSugExceptionを投げる. */
    ConfigProvider load() throws SugException;
}
