package dev.sugawa.serverunneedglobalip.fabric;

import dev.sugawa.serverunneedglobalip.core.config.ConfigType;
import dev.sugawa.serverunneedglobalip.fabric.config.ConfigFileException;
import dev.sugawa.serverunneedglobalip.fabric.config.TomlConfigProvider;
import net.fabricmc.loader.api.FabricLoader;

/** Fabricのconfigディレクトリからtomlを読む. */
public final class FabricConfigLoader {
    private FabricConfigLoader() {}

    /**
     * 種類のtomlファイルを読む.
     *
     * @param types 読む種類.サーバはCOMMONとSERVER,クライアントはCOMMON
     * @return 読んだ値を返すConfigProvider
     * @throws ConfigFileException ファイルを読めないとき
     */
    public static TomlConfigProvider load(ConfigType... types) throws ConfigFileException {
        return TomlConfigProvider.load(
                FabricLoader.getInstance().getConfigDir(), SugMod.MOD_ID, types);
    }
}
