package dev.sugawa.serverunneedglobalip.core.config;

/** サーバとクライアントがアドレスを交換する方法. */
public enum SignalingMode {
    /** localhostでHTTPを待ち受け, 利用者が用意したトンネルで公開する. */
    HTTP
}
