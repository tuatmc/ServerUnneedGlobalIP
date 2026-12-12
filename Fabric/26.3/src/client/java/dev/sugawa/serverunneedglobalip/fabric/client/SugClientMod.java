package dev.sugawa.serverunneedglobalip.fabric.client;

import dev.sugawa.serverunneedglobalip.fabric.SugMod;
import net.fabricmc.api.ClientModInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** クライアントだけで読み込まれるModの入口. */
public final class SugClientMod implements ClientModInitializer {
    /** ModIDを名前に持つロガー. */
    private static final Logger LOGGER = LoggerFactory.getLogger(SugMod.MOD_ID);

    /** クライアント側の読み込みを記録する. */
    @Override
    public void onInitializeClient() {
        LOGGER.info("ServerUnneedGlobalIPのクライアント側を読み込みました");
    }
}
