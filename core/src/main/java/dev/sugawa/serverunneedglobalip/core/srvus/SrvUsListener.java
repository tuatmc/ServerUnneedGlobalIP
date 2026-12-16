package dev.sugawa.serverunneedglobalip.core.srvus;

/**
 * {@link SrvUsTunnel}からの通知. トンネルのスレッドから順に呼ぶので, ブロックしてはいけない.
 *
 * <p>閉じるのと同時に起きたことは, 閉じた後に1回だけ届くことがある.
 */
public interface SrvUsListener {
    /** 公開した. 最初につながったときと, つなぎ直してアドレスが変わったときに呼ぶ. */
    void onPublished(SrvUsAddresses addresses);

    /** 前と同じアドレスでつなぎ直した. */
    void onReconnected();

    /** つながらないか, 切れた. 自動でつなぎ直す. 失敗が続く間は最初の1回だけ呼ぶ. */
    void onDisconnected(SrvUsException cause);

    /** ホスト鍵が保存したものと違うため, つなぎ直すのをやめた. 文に対処を含む. */
    void onHostKeyMismatch(SrvUsException cause);
}
