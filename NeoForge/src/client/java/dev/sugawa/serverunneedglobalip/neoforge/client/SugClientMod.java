package dev.sugawa.serverunneedglobalip.neoforge.client;

import dev.sugawa.serverunneedglobalip.core.client.SugClient;
import dev.sugawa.serverunneedglobalip.core.config.ConfigType;
import dev.sugawa.serverunneedglobalip.minecraft.client.SugClientHolder;
import dev.sugawa.serverunneedglobalip.neoforge.NeoForgeConfigProvider;
import dev.sugawa.serverunneedglobalip.neoforge.SugMod;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;

/** クライアントだけで読み込まれるModの入口. */
@Mod(value = SugMod.MOD_ID, dist = Dist.CLIENT)
public final class SugClientMod {
    /** 設定を読み, {@code .sug}のサーバに接続できるようにする. */
    public SugClientMod(ModContainer container) {
        SugClientHolder.initialize(
                new SugClient(NeoForgeConfigProvider.load(container, ConfigType.COMMON)));
    }
}
