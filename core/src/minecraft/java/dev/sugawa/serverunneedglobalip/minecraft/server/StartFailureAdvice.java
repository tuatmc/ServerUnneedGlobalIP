package dev.sugawa.serverunneedglobalip.minecraft.server;

import dev.sugawa.serverunneedglobalip.core.SugException;
import dev.sugawa.serverunneedglobalip.core.signaling.SignalingException;
import dev.sugawa.serverunneedglobalip.core.signaling.SignalingLimitException;
import dev.sugawa.serverunneedglobalip.core.signaling.http.HttpPortUnavailableException;
import dev.sugawa.serverunneedglobalip.core.stun.StunConnectionFaildException;
import dev.sugawa.serverunneedglobalip.core.stun.UnSupportedNATException;
import java.io.IOException;
import java.net.BindException;

/** 始められなかったときに, サーバの管理者がすること. */
final class StartFailureAdvice {
    private StartFailureAdvice() {}

    /** 例外の型で選ぶ. 上に無いSugExceptionは, 設定ファイルの誤りだけ. */
    static String of(Exception cause) {
        return switch (cause) {
            case UnSupportedNATException e -> "ルータのNATの種類をコーンNATに変えるか, 別の回線を使ってください";
            case StunConnectionFaildException e ->
                    "インターネット接続と, ファイアウォールがUDPを止めていないかを確かめてください."
                            + " 直らなければ, 設定のSTUN1とSTUN2を別のSTUNサーバに変えてください";
            case SignalingLimitException e -> "Ntfyの制限が解けるまで, 時間をおいてください";
            case HttpPortUnavailableException e -> "設定のHTTP_PORTを, 他のプログラムが使っていないTCPのポートに変えてください";
            case SignalingException e -> "インターネット接続と, https://ntfy.sh を開けるかを確かめてください";
            case SugException e ->
                    "設定ファイル (serverunneedglobalip-common.tomlか"
                            + "serverunneedglobalip-server.toml) を直してください";
            case BindException e -> "設定のSUG_PORTを, 他のプログラムが使っていないUDPのポートに変えてください";
            case IOException e ->
                    "インターネット接続を確かめてください. 直らなければ, 設定のSERVER_IPにこのマシンのLANのIPアドレスを書いてください";
            default -> "Modの不具合の可能性があります. このログを添えて開発者に知らせてください";
        };
    }
}
