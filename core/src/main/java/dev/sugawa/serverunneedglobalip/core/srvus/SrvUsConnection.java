package dev.sugawa.serverunneedglobalip.core.srvus;

import java.io.Closeable;

/** srv.usへの1回の接続. {@link #close}の他は, 1つのスレッドから呼ぶ. */
interface SrvUsConnection extends Closeable {
    /** つないで公開し, アドレスが決まるまでブロックする. */
    SrvUsAddresses open() throws SrvUsException;

    /** {@link #open}の後, 切れるか閉じられるまでブロックする. */
    void awaitDisconnected();

    /** 切る. どのスレッドから呼んでもよく, ブロックしない. 実行中の{@link #open}は失敗する. */
    @Override
    void close();
}
