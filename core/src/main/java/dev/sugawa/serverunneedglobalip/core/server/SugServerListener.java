package dev.sugawa.serverunneedglobalip.core.server;

import java.net.InetSocketAddress;

/** {@link SugServer}からの通知. 複数のスレッドから呼ばれるので, ブロックしてはいけない. */
public interface SugServerListener {
    /** NATチェックに成功し, プレイヤーが入力するアドレスが決まった. {@link SugServer#start}の中で呼ばれる. */
    void onAddressDecided(String address);

    /** serverinfoを送り直せなかった. 時間をおいて自動でやり直す. */
    void onServerInfoFailed(Exception cause);

    /** プレイヤーの接続に失敗した. clientは自己申告のアドレス. */
    void onConnectFailed(InetSocketAddress client, Exception cause);
}
