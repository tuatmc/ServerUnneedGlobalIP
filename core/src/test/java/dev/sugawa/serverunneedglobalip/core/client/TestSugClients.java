package dev.sugawa.serverunneedglobalip.core.client;

import dev.sugawa.serverunneedglobalip.core.config.ConfigProvider;
import java.net.URI;

/** 他のパッケージのテストから, 偽Ntfyを使うクライアントを作る. */
public final class TestSugClients {
    private TestSugClients() {}

    public static SugClient create(ConfigProvider config, URI ntfyUri) {
        return new SugClient(config, ntfyUri);
    }
}
