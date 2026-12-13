package dev.sugawa.serverunneedglobalip.forge.client;

import dev.sugawa.serverunneedglobalip.core.SugException;
import dev.sugawa.serverunneedglobalip.core.client.SugClient;
import dev.sugawa.serverunneedglobalip.core.config.ConfigProvider;
import dev.sugawa.serverunneedglobalip.core.config.ConfigType;
import dev.sugawa.serverunneedglobalip.forge.ForgeConfigProvider;
import dev.sugawa.serverunneedglobalip.forge.SugMod;
import dev.sugawa.serverunneedglobalip.minecraft.client.SugClientHolder;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** クライアントの処理. */
public final class SugClientMod {
    /** ModIDを名前に持つロガー. */
    private static final Logger LOGGER = LoggerFactory.getLogger(SugMod.MOD_ID);

    private SugClientMod() {}

    /** 設定を読み, {@code .sug}のサーバに接続できるようにする. */
    public static void initialize() {
        SugClientHolder.initialize(new SugClient(loadConfig()));
    }

    /** 設定ファイルを読む. 読めなければファイルを残し, デフォルトの値を使う. */
    private static ConfigProvider loadConfig() {
        try {
            return ForgeConfigProvider.load(ConfigType.COMMON);
        } catch (SugException e) {
            LOGGER.error("設定ファイルを読めないため, デフォルトの値を使います", e);
            return ForgeConfigProvider.defaults();
        }
    }
}
