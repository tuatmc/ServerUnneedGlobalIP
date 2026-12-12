package dev.sugawa.serverunneedglobalip.fabric;

import net.fabricmc.api.ModInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** サーバとクライアントの両方で読み込まれるModの入口. */
public final class SugMod implements ModInitializer {
    /** ModID. */
    public static final String MOD_ID = "serverunneedglobalip";

    /** ModIDを名前に持つロガー. */
    private static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    /** Modの読み込みを記録する. */
    @Override
    public void onInitialize() {
        LOGGER.info("ServerUnneedGlobalIPを読み込みました");
    }
}
