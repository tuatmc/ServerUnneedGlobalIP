package dev.sugawa.serverunneedglobalip.minecraft.client;

import dev.sugawa.serverunneedglobalip.core.SugException;
import dev.sugawa.serverunneedglobalip.core.client.ListedServer;
import dev.sugawa.serverunneedglobalip.core.client.SugClient;
import dev.sugawa.serverunneedglobalip.core.signaling.GameVersion;
import java.io.IOException;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.network.chat.Component;

/** サーバ一覧の{@code .sug}の項目に, 取得した情報を入れる. */
public final class SugServerPing {
    private SugServerPing() {}

    /**
     * {@code .sug}なら, 問い合わせて表示するまでブロックし, trueを返す. それ以外は何もしない.
     *
     * <p>サーバの情報を取得できなければ, バニラに×印を出させる例外を投げる.
     */
    public static boolean pingIfSug(ServerData data, Runnable onPongResponse) {
        String host = ServerAddress.parseString(data.ip).getHost();
        if (!SugClient.isSugAddress(host)) {
            return false;
        }
        ping(data, host);
        onPongResponse.run();
        return true;
    }

    /** 取得した情報を項目に入れる. */
    private static void ping(ServerData data, String host) {
        data.motd = Component.translatable("multiplayer.status.pinging");
        data.playerList = List.of();
        ListedServer server = list(data, host);
        data.motd = Component.literal(server.info().motd());
        showVersion(data, server.info().version());
        server.natFailure()
                .ifPresentOrElse(
                        cause -> showNatFailure(data, host, cause),
                        () -> showUnknownPlayerCount(data));
    }

    /** 取得に失敗していれば, バニラの「接続できません」を理由に置き換える. */
    public static void showFailure(ServerData data) {
        if (data.state() == ServerData.State.UNREACHABLE && !data.playerList.isEmpty()) {
            data.motd = data.playerList.getFirst();
        }
    }

    /** サーバの情報を取得する. 失敗の理由は, バニラがmotdを上書きするのでplayerListに残す. */
    private static ListedServer list(ServerData data, String host) {
        try {
            return SugClientHolder.get().list(host);
        } catch (SugException | IOException | RuntimeException e) {
            ConnectionFailure.log(host, e);
            data.playerList =
                    List.of(ConnectionFailure.describe(e).copy().withStyle(ChatFormatting.RED));
            throw new IllegalStateException("サーバの情報を取得できませんでした", e);
        }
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
