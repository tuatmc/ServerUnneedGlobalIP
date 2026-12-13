package dev.sugawa.serverunneedglobalip.core.client;

import dev.sugawa.serverunneedglobalip.core.config.ConfigProvider;
import java.net.URI;

/** 他のパッケージのテストから, 偽Ntfyやローカルの待ち受けを使うクライアントを作る. */
public final class TestSugClients {
    private TestSugClients() {}

    public static SugClient create(ConfigProvider config, URI ntfyUri) {
        return create(config, ntfyUri, URI.create("https://unused.invalid/"));
    }

    /** HTTPモードのサーバには, ホスト名によらずhttpBaseUriに問い合わせる. */
    public static SugClient create(ConfigProvider config, URI ntfyUri, URI httpBaseUri) {
        return new SugClient(config, ntfyUri, host -> httpBaseUri);
    }
}
