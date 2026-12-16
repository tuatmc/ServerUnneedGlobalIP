package dev.sugawa.serverunneedglobalip.core.server;

import dev.sugawa.serverunneedglobalip.core.srvus.SrvUsAddresses;
import dev.sugawa.serverunneedglobalip.core.srvus.SrvUsException;
import dev.sugawa.serverunneedglobalip.core.srvus.SrvUsListener;

/**
 * 通知をそのまま渡し, ユーザー名のアドレスが付かなければ, 公開の後に知らせる.
 *
 * @param listener 通知先
 * @param user 設定のGITHUBLAB_USER
 * @param key 設定のKEY
 */
record UserNameCheck(SugServerListener listener, String user, String key) implements SrvUsListener {
    /** 公開を知らせ, アドレスを確かめる. */
    @Override
    public void onPublished(SrvUsAddresses addresses) {
        listener.onPublished(addresses);
        if (!addresses.hasUserName()) {
            listener.onUserNameMissing(user, key);
        }
    }

    /** そのまま渡す. */
    @Override
    public void onReconnected() {
        listener.onReconnected();
    }

    /** そのまま渡す. */
    @Override
    public void onDisconnected(SrvUsException cause) {
        listener.onDisconnected(cause);
    }

    /** そのまま渡す. */
    @Override
    public void onHostKeyMismatch(SrvUsException cause) {
        listener.onHostKeyMismatch(cause);
    }
}
