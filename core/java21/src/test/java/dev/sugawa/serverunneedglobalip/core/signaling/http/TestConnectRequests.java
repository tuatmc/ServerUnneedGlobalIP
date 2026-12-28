package dev.sugawa.serverunneedglobalip.core.signaling.http;

import java.net.InetSocketAddress;

/** Creates connect requests without HTTP, for tests in other packages. */
public final class TestConnectRequests {
    private TestConnectRequests() {}

    public static HttpConnectRequest from(InetSocketAddress client) {
        return new HttpConnectRequest(client);
    }
}
