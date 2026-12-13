package dev.sugawa.serverunneedglobalip.core.server;

import java.net.InetSocketAddress;

/** {@link SugServer}からの通知. 複数のスレッドから呼ばれるので, ブロックしてはいけない. */
public interface SugServerListener {
    /** NATチェックに成功し, Ntfyモードでプレイヤーが入力するアドレスが決まった. {@link SugServer#start}の中で呼ばれる. */
    void onAddressDecided(String address);

    /** 作ったトピックを設定ファイルに書けなかった. 作ったトピックで続ける. {@link SugServer#start}の中で呼ばれる. */
    void onTopicSaveFailed(Exception cause);

    /** NATチェックに成功し, HTTPモードで待ち受けを始めた. {@link SugServer#start}の中で呼ばれる. */
    void onHttpModeStarted(InetSocketAddress listening);

    /** serverinfoを更新できなかった. 時間をおいて自動でやり直す. */
    void onServerInfoFailed(Exception cause);

    /** プレイヤーの接続に失敗した. clientは自己申告のアドレス. */
    void onConnectFailed(InetSocketAddress client, Exception cause);
}
