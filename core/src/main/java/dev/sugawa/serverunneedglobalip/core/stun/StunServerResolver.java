package dev.sugawa.serverunneedglobalip.core.stun;

import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.UnknownHostException;
import java.util.Arrays;

/** "ホスト:ポート"の形のSTUNサーバをIPv4アドレスにする. */
public final class StunServerResolver {
    private StunServerResolver() {}

    /** 名前解決する. 形が正しくないかIPv4アドレスが無ければ失敗する. */
    public static InetSocketAddress resolve(String server) throws StunConnectionFaildException {
        int separator = server.lastIndexOf(':');
        if (separator <= 0) {
            throw new StunConnectionFaildException("Invalid STUN server address: " + server);
        }
        try {
            int port = Integer.parseInt(server.substring(separator + 1));
            return new InetSocketAddress(resolveIpv4(server.substring(0, separator)), port);
        } catch (IllegalArgumentException e) {
            throw new StunConnectionFaildException("Invalid STUN server address: " + server, e);
        } catch (UnknownHostException e) {
            throw new StunConnectionFaildException(
                    "Could not resolve the STUN server name: " + server, e);
        }
    }

    /** 最初のIPv4アドレスを選ぶ. */
    private static InetAddress resolveIpv4(String host) throws UnknownHostException {
        return Arrays.stream(InetAddress.getAllByName(host))
                .filter(Inet4Address.class::isInstance)
                .findFirst()
                .orElseThrow(() -> new UnknownHostException(host));
    }
}
