package dev.sugawa.serverunneedglobalip.fabric.client;

import dev.sugawa.serverunneedglobalip.core.client.SugClient;
import dev.sugawa.serverunneedglobalip.core.config.ConfigProvider;
import dev.sugawa.serverunneedglobalip.core.config.ConfigType;
import dev.sugawa.serverunneedglobalip.fabric.FabricConfigLoader;
import dev.sugawa.serverunneedglobalip.fabric.SugMod;
import dev.sugawa.serverunneedglobalip.fabric.config.ConfigFileException;
import dev.sugawa.serverunneedglobalip.minecraft.client.SugClientHolder;
import net.fabricmc.api.ClientModInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** クライアントだけで読み込まれるModの入口. */
public final class SugClientMod implements ClientModInitializer {
    /** ModIDを名前に持つロガー. */
    private static final Logger LOGGER = LoggerFactory.getLogger(SugMod.MOD_ID);

    /** 設定を読み, このModを入れたサーバに接続できるようにする. */
    @Override
    public void onInitializeClient() {
        SugClientHolder.initialize(new SugClient(loadConfig()));
    }

    /** 設定ファイルを読む. 読めなければファイルを残し, デフォルトの値を使う. */
    private static ConfigProvider loadConfig() {
        try {
            return FabricConfigLoader.load(ConfigType.COMMON);
        } catch (ConfigFileException e) {
            LOGGER.error("Could not read the config file. Using the default values", e);
            return new DefaultConfigProvider();
        }
    }
}
