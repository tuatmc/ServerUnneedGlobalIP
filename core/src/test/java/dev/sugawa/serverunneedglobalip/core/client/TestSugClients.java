package dev.sugawa.serverunneedglobalip.core.client;

import dev.sugawa.serverunneedglobalip.core.config.ConfigProvider;
import java.net.URI;

/** Creates clients that use a local listener, for tests in other packages. */
public final class TestSugClients {
    private TestSugClients() {}

    /**
     * Creates a client that sends requests for servers exposed over https to httpBaseUri, whatever
     * the host name.
     */
    public static SugClient create(ConfigProvider config, URI httpBaseUri) {
        return new SugClient(config, host -> httpBaseUri);
    }
}
