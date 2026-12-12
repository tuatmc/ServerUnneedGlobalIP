package dev.sugawa.serverunneedglobalip.core.udp;

import java.net.InetSocketAddress;
import java.nio.ByteBuffer;

/** 受信したデータグラムを処理する. */
@FunctionalInterface
public interface DatagramHandler {
    /** 受信スレッドで呼ばれる. 処理したらtrueを返し, 以降のhandlerには渡さない. 中身は書き換えない. */
    boolean handle(InetSocketAddress from, ByteBuffer data);
}
