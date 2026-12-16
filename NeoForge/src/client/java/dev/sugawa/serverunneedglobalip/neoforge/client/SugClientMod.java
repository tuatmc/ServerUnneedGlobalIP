package dev.sugawa.serverunneedglobalip.neoforge.client;

import dev.sugawa.serverunneedglobalip.core.SugException;
import dev.sugawa.serverunneedglobalip.core.client.SugClient;
import dev.sugawa.serverunneedglobalip.core.config.ConfigProvider;
import dev.sugawa.serverunneedglobalip.core.config.ConfigType;
import dev.sugawa.serverunneedglobalip.minecraft.client.SugClientHolder;
import dev.sugawa.serverunneedglobalip.neoforge.NeoForgeConfigProvider;
import dev.sugawa.serverunneedglobalip.neoforge.SugMod;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** クライアントだけで読み込まれるModの入口. */
@Mod(value = SugMod.MOD_ID, dist = Dist.CLIENT)
public final class SugClientMod {
    /** ModIDを名前に持つロガー. */
    private static final Logger LOGGER = LoggerFactory.getLogger(SugMod.MOD_ID);

    /** 設定を読み, このModを入れたサーバに接続できるようにする. */
    public SugClientMod(ModContainer container) {
        SugClientHolder.initialize(new SugClient(loadConfig(container)));
    }

    /** 設定ファイルを読む. 読めなければファイルを残し, デフォルトの値を使う. */
    private static ConfigProvider loadConfig(ModContainer container) {
        try {
            return NeoForgeConfigProvider.load(container, ConfigType.COMMON);
        } catch (SugException e) {
            LOGGER.error("Could not read the config file. Using the default values", e);
            return NeoForgeConfigProvider.defaults();
        }
    }
}
