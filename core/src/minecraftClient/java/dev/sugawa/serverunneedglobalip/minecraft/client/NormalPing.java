package dev.sugawa.serverunneedglobalip.minecraft.client;

import java.net.UnknownHostException;

/** バニラのサーバ一覧の問い合わせ. TCPの接続ができるまでブロックし, できなければ例外を投げる. */
@FunctionalInterface
public interface NormalPing {
    /** 問い合わせを始める. */
    void ping() throws UnknownHostException;
}
