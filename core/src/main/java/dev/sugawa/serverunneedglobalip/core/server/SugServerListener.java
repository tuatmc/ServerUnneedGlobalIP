package dev.sugawa.serverunneedglobalip.core.server;

import dev.sugawa.serverunneedglobalip.core.srvus.SrvUsListener;
import java.net.InetSocketAddress;

/**
 * {@link SugServer}からの通知. 複数のスレッドから呼ばれるので, ブロックしてはいけない. {@link SrvUsListener}の通知はSRV_USモードだけで届く.
 */
public interface SugServerListener extends SrvUsListener {
    /** HTTPモードで準備ができた. {@link SugServer#start}の最後に呼ばれる. */
    void onHttpModeStarted(InetSocketAddress listening);

    /** 使う鍵のパスを設定のKEYに書けなかった. このまま続ける. */
    void onKeySaveFailed(String key, Exception cause);

    /** srv.usで公開したが, GITHUBLAB_USERの名前のアドレスが付かなかった. userは設定のGITHUBLAB_USER, keyは設定のKEY. */
    void onUserNameMissing(String user, String key);

    /** serverinfoを更新できなかった. 時間をおいて自動でやり直す. */
    void onServerInfoFailed(Exception cause);

    /** プレイヤーの接続に失敗した. clientは自己申告のアドレス. */
    void onConnectFailed(InetSocketAddress client, Exception cause);
}
