package dev.sugawa.serverunneedglobalip.core.server;

import dev.sugawa.serverunneedglobalip.core.SugException;
import dev.sugawa.serverunneedglobalip.core.config.ConfigItem;
import dev.sugawa.serverunneedglobalip.core.config.ConfigProvider;
import dev.sugawa.serverunneedglobalip.core.config.SrvUsConfig;
import dev.sugawa.serverunneedglobalip.core.srvus.SrvUsListener;
import dev.sugawa.serverunneedglobalip.core.srvus.SshKey;
import dev.sugawa.serverunneedglobalip.core.srvus.SshKeyStore;
import java.io.Closeable;
import java.nio.file.Path;

/**
 * SRV_USモードだけで行うこと. 鍵を用意し, HTTPの待ち受けをsrv.usで公開する.
 *
 * @param gameDirectory Minecraftのゲームディレクトリ
 * @param config 作った鍵のパスを書く設定
 * @param opener トンネルの始め方
 * @param listener 通知先
 */
record SrvUsMode(
        Path gameDirectory,
        ConfigProvider config,
        TunnelOpener opener,
        SugServerListener listener) {

    /** 鍵が無ければ作り, トンネルを始める. つながるのは待たない. */
    Closeable start(SrvUsConfig settings, int httpPort) throws SugException {
        SshKey key =
                new SshKeyStore(gameDirectory).prepare(settings.key(), settings.typeToGenerate());
        key.keyToSave().ifPresent(this::saveKey);
        return opener.open(
                gameDirectory,
                key,
                settings.user(),
                httpPort,
                tunnelListener(settings.user(), key.keyToSave().orElse(settings.key())));
    }

    /** 設定のKEYに書く. 書けなくても, 次の起動では既定の場所の鍵を使うので続ける. */
    private void saveKey(String key) {
        try {
            config.save(ConfigItem.KEY, key);
        } catch (SugException e) {
            listener.onKeySaveFailed(key, e);
        }
    }

    /** ユーザー名を設定したときだけ, その名前のアドレスが付いたかを確かめる. */
    private SrvUsListener tunnelListener(String user, String key) {
        return user.isEmpty() ? listener : new UserNameCheck(listener, user, key);
    }
}
