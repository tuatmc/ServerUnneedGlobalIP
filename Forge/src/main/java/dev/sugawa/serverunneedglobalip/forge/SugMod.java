package dev.sugawa.serverunneedglobalip.forge;

import dev.sugawa.serverunneedglobalip.forge.client.SugClientMod;
import dev.sugawa.serverunneedglobalip.forge.server.SugServerMod;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.loading.FMLEnvironment;

/** Modの入口. Forgeは入口を1つしか持てないので, ここで専用サーバとクライアントに分ける. */
@Mod(SugMod.MOD_ID)
public final class SugMod {
    /** ModID. */
    public static final String MOD_ID = "serverunneedglobalip";

    /** 専用サーバならサーバの, クライアントならクライアントの処理を用意する. もう一方のクラスは読み込まない. */
    public SugMod() {
        if (FMLEnvironment.dist.isDedicatedServer()) {
            SugServerMod.register();
        } else {
            SugClientMod.initialize();
        }
    }
}
