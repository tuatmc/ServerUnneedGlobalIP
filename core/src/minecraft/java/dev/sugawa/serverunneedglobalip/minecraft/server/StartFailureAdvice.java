package dev.sugawa.serverunneedglobalip.minecraft.server;

import dev.sugawa.serverunneedglobalip.core.SugException;
import dev.sugawa.serverunneedglobalip.core.signaling.http.HttpPortUnavailableException;
import dev.sugawa.serverunneedglobalip.core.srvus.SrvUsException;
import dev.sugawa.serverunneedglobalip.core.srvus.SshKeyException;
import dev.sugawa.serverunneedglobalip.core.stun.StunConnectionFaildException;
import dev.sugawa.serverunneedglobalip.core.stun.UnSupportedNATException;
import java.io.IOException;
import java.net.BindException;

/** 始められなかったときに, サーバの管理者がすること. */
final class StartFailureAdvice {
    /** 理由の文に対処が書いてあるとき. */
    private static final String FOLLOW_REASON = "Follow the instructions in the reason above";

    private StartFailureAdvice() {}

    /** 例外の型で選ぶ. 上に無いSugExceptionは, 設定ファイルの誤りだけ. */
    static String of(Exception cause) {
        return switch (cause) {
            case UnSupportedNATException e ->
                    "Change SUG_PORT in the config to another UDP port."
                            + " If that does not help, change the NAT type of your router to cone"
                            + " NAT, or use a different network";
            case StunConnectionFaildException e ->
                    "Check your internet connection and that a firewall is not blocking UDP."
                            + " If that does not help, change STUN1 and STUN2 in the config to other"
                            + " STUN servers";
            case HttpPortUnavailableException e ->
                    "Change HTTP_PORT in the config to a TCP port that no other program is using";
            case SshKeyException e -> FOLLOW_REASON;
            case SrvUsException e -> FOLLOW_REASON;
            case SugException e ->
                    "Fix the config file (serverunneedglobalip-common.toml or"
                            + " serverunneedglobalip-server.toml)";
            case BindException e ->
                    "Change SUG_PORT in the config to a UDP port that no other program is using";
            case IOException e ->
                    "Check your internet connection. If that does not help, set SERVER_IP in the"
                            + " config to the LAN IP address of this machine";
            default -> "This may be a bug in the mod. Report it to the developer with this log";
        };
    }
}
