package dev.sugawa.serverunneedglobalip.minecraft.server;

import java.net.InetSocketAddress;

/** MinecraftのTCPの待ち受け. mixinがServerConnectionListenerに実装する. */
public interface TcpListener {
    /** 実際に待ち受けているアドレス. server-portが0でも, OSが割り当てたポートを返す. */
    InetSocketAddress sugTcpAddress();
}
