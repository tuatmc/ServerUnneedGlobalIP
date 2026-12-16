package dev.sugawa.serverunneedglobalip.minecraft.client;

import dev.sugawa.serverunneedglobalip.core.client.ListedServer;
import dev.sugawa.serverunneedglobalip.core.client.SugClient;
import dev.sugawa.serverunneedglobalip.core.signaling.GameVersion;
import java.net.UnknownHostException;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.network.chat.Component;

/** サーバ一覧のHTTPモードのサーバの項目に, 取得した情報を入れる. */
public final class SugServerPing {
    private SugServerPing() {}

    /**
     * HTTPモードのサーバでありうるアドレスなら, 通常の問い合わせも行って表示するまでブロックし, trueを返す. それ以外は何もしない.
     *
     * <p>どちらのサーバでもなければ, バニラと同じ例外を投げる.
     *
     * @param normalPing 同じ引数でバニラの問い合わせを行う処理. 中ではこのメソッドはfalseを返す
     */
    public static boolean pingIfSug(ServerData data, Runnable onPongResponse, NormalPing normalPing)
            throws UnknownHostException {
        String host = ServerAddress.parseString(data.ip).getHost();
        if (HttpModePing.isNormalPing() || !SugClient.mayBeHttpServer(data.ip)) {
            return false;
        }
        HttpModePing.ping(data, host, onPongResponse, normalPing);
        return true;
    }

    /** 取得した情報を項目に入れる. */
    static void show(ServerData data, String host, ListedServer server) {
        data.playerList = List.of();
        data.motd = Component.literal(server.info().motd());
        showVersion(data, server.info().version());
        server.natFailure()
                .ifPresentOrElse(
                        cause -> showNatFailure(data, host, cause),
                        () -> showUnknownPlayerCount(data));
    }

    /** バージョンを入れる. 違いはバニラがプロトコル番号で判定する. */
    private static void showVersion(ServerData data, GameVersion version) {
        data.version =
                version.name().isEmpty()
                        ? Component.translatable("multiplayer.status.old")
                        : Component.literal(version.name());
        data.protocol = version.protocol();
    }

    /** 人数の代わりに, バニラで人数が分からないときの表示を入れる. */
    private static void showUnknownPlayerCount(ServerData data) {
        data.status =
                Component.translatable("multiplayer.status.unknown")
                        .withStyle(ChatFormatting.DARK_GRAY);
    }

    /** 人数の代わりに短い警告を, 重ねたときの説明に理由を入れる. */
    private static void showNatFailure(ServerData data, String host, Exception cause) {
        ConnectionFailure.log(host, cause);
        data.status =
                Component.translatable("serverunneedglobalip.status.nat_failed")
                        .withStyle(ChatFormatting.RED);
        data.playerList =
                ConnectionFailure.describe(cause)
                        .getString()
                        .lines()
                        .<Component>map(Component::literal)
                        .toList();
    }
}
