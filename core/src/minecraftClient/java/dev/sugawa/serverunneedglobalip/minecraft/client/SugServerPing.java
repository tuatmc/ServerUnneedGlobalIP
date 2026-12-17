package dev.sugawa.serverunneedglobalip.minecraft.client;

import dev.sugawa.serverunneedglobalip.core.client.ListedServer;
import dev.sugawa.serverunneedglobalip.core.client.SugClient;
import dev.sugawa.serverunneedglobalip.core.client.TargetServer;
import java.net.UnknownHostException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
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
        TargetServer server = AddressProperties.targetOf(ServerAddress.parseString(data.ip));
        if (HttpModePing.isNormalPing()
                || StatusReplay.isReplaying()
                || !SugClient.mayBeHttpServer(AddressProperties.removeFrom(data.ip))) {
            return false;
        }
        HttpModePing.ping(data, server, onPongResponse, normalPing);
        return true;
    }

    /** 取得した情報を項目に入れる. */
    static void show(ServerData data, String host, ListedServer server, NormalPing normalPing)
            throws UnknownHostException {
        Optional<String> status = server.info().status();
        if (status.isEmpty() || !StatusReplay.replay(host, status.get(), normalPing)) {
            showUnknownPlayerCount(data);
        }
        server.natFailure().ifPresent(cause -> showNatFailure(data, host, cause));
    }

    /** 人数の代わりに, バニラで人数が分からないときの表示を入れる. バージョンは変えず, 違うとは表示しない. */
    private static void showUnknownPlayerCount(ServerData data) {
        data.playerList = List.of();
        data.status =
                Component.translatable("multiplayer.status.unknown")
                        .withStyle(ChatFormatting.DARK_GRAY);
    }

    /** 人数の代わりに短い警告を入れる. 重ねたときの説明には, 理由, 人数, 参加者名の順に並べる. */
    private static void showNatFailure(ServerData data, String host, Exception cause) {
        ConnectionFailure.log(host, cause);
        List<Component> tooltip = new ArrayList<>();
        ConnectionFailure.describe(cause)
                .getString()
                .lines()
                .forEach(line -> tooltip.add(Component.literal(line)));
        tooltip.add(data.status);
        tooltip.addAll(data.playerList);
        data.playerList = tooltip;
        data.status =
                Component.translatable("serverunneedglobalip.status.nat_failed")
                        .withStyle(ChatFormatting.RED);
    }
}
