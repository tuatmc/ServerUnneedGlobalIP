package dev.sugawa.serverunneedglobalip.core.signaling.http;

import java.net.InetSocketAddress;

/** 他のパッケージのテストから, HTTPを通さずに接続要求を作る. */
public final class TestConnectRequests {
    private TestConnectRequests() {}

    public static HttpConnectRequest from(InetSocketAddress client) {
        return new HttpConnectRequest(client);
    }
}
