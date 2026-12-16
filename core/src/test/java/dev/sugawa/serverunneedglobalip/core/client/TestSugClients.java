package dev.sugawa.serverunneedglobalip.core.client;

import dev.sugawa.serverunneedglobalip.core.config.ConfigProvider;
import java.net.URI;

/** 他のパッケージのテストから, ローカルの待ち受けを使うクライアントを作る. */
public final class TestSugClients {
    private TestSugClients() {}

    /** HTTPモードのサーバには, ホスト名によらずhttpBaseUriに問い合わせる. */
    public static SugClient create(ConfigProvider config, URI httpBaseUri) {
        return new SugClient(config, host -> httpBaseUri);
    }
}
