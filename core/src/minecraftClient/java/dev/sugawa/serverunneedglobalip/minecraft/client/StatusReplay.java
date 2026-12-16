package dev.sugawa.serverunneedglobalip.minecraft.client;

import io.netty.buffer.Unpooled;
import java.net.UnknownHostException;
import java.util.Optional;
import net.minecraft.network.Connection;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.status.ClientboundStatusResponsePacket;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** HTTPで受け取ったstatusを, バニラの問い合わせの応答として処理させる. 表示は通常の接続と同じになる. */
public final class StatusReplay {
    /** ロガー. */
    private static final Logger LOGGER = LoggerFactory.getLogger(StatusReplay.class);

    /** このスレッドの問い合わせに返す応答. 再生中でなければ無い. */
    private static final ThreadLocal<ClientboundStatusResponsePacket> RESPONSE =
            new ThreadLocal<>();

    private StatusReplay() {}

    /** バニラの問い合わせで処理させ, trueを返す. 読めないstatusなら何もせずfalseを返す. */
    static boolean replay(String host, String status, NormalPing normalPing)
            throws UnknownHostException {
        Optional<ClientboundStatusResponsePacket> response = decode(host, status);
        if (response.isEmpty()) {
            return false;
        }
        RESPONSE.set(response.get());
        try {
            normalPing.ping();
        } finally {
            RESPONSE.remove();
        }
        return true;
    }

    /** このスレッドで再生しているか. */
    static boolean isReplaying() {
        return RESPONSE.get() != null;
    }

    /** 再生中なら, サーバにつながずに応答する接続を返す. */
    public static Optional<Connection> connection() {
        return Optional.ofNullable(RESPONSE.get()).map(ReplayConnection::new);
    }

    /** 通常の応答と同じ方法で読む. 相手の作り方によってはErrorも起きる. 相手の本文はログに出さない. */
    private static Optional<ClientboundStatusResponsePacket> decode(String host, String status) {
        try {
            FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
            buffer.writeUtf(status);
            return Optional.of(ClientboundStatusResponsePacket.STREAM_CODEC.decode(buffer));
        } catch (RuntimeException | StackOverflowError | OutOfMemoryError e) {
            LOGGER.warn("Could not read the status of {}: {}", host, e.getClass().getName());
            return Optional.empty();
        }
    }
}
