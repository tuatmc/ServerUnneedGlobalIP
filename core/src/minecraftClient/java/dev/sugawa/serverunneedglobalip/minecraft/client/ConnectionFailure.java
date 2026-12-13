package dev.sugawa.serverunneedglobalip.minecraft.client;

import com.google.common.base.Throwables;
import dev.sugawa.serverunneedglobalip.core.client.InvalidSugAddressException;
import dev.sugawa.serverunneedglobalip.core.client.SugClient;
import dev.sugawa.serverunneedglobalip.core.config.InvalidConfigException;
import dev.sugawa.serverunneedglobalip.core.session.HelloTimeoutException;
import dev.sugawa.serverunneedglobalip.core.signaling.ResponseTimeoutException;
import dev.sugawa.serverunneedglobalip.core.signaling.ServerInfoNotFoundException;
import dev.sugawa.serverunneedglobalip.core.signaling.SignalingException;
import dev.sugawa.serverunneedglobalip.core.signaling.SignalingLimitException;
import dev.sugawa.serverunneedglobalip.core.stun.StunConnectionFaildException;
import dev.sugawa.serverunneedglobalip.core.stun.UnSupportedNATException;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import net.minecraft.network.chat.Component;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** 失敗の理由を画面とログに出す. 自分と相手のIPアドレスは出さない. */
final class ConnectionFailure {
    /** ロガー. */
    private static final Logger LOGGER = LoggerFactory.getLogger(ConnectionFailure.class);

    /** 理由の文のキーの先頭. */
    private static final String KEY_PREFIX = "serverunneedglobalip.error.";

    /** ポートを含むことがあるIPv4アドレス. */
    private static final Pattern IP_ADDRESS =
            Pattern.compile("/?\\d{1,3}(\\.\\d{1,3}){3}(:\\d{1,5})?");

    private ConnectionFailure() {}

    /** 利用者に見せる理由を返す. シグナリングの失敗は, Ntfyモードかで文を変える. */
    static Component describe(String host, Exception cause) {
        boolean ntfy = SugClient.isSugAddress(host);
        return switch (cause) {
            case UnSupportedNATException e -> reason("unsupported_nat");
            case StunConnectionFaildException e -> reason("stun");
            case HelloTimeoutException e -> reason("hello");
            case SignalingLimitException e -> reason(ntfy ? "signaling_limit" : "http_limit");
            case ServerInfoNotFoundException e -> reason("server_not_found");
            case ResponseTimeoutException e -> reason("no_response");
            case SignalingException e -> reason(ntfy ? "signaling" : "http");
            case InvalidConfigException e -> reason("config", e.getMessage());
            case InvalidSugAddressException e -> reason("invalid_address");
            default -> reason("unexpected");
        };
    }

    /** 元の例外も含めてログに出す. 想定外の例外だけスタックトレースを付ける. */
    static void log(String host, Exception cause) {
        if (cause instanceof RuntimeException) {
            String trace = Throwables.getStackTraceAsString(cause);
            LOGGER.error("{}の処理中に想定外のエラーが起きました: {}", host, withoutIpAddresses(trace));
        } else {
            LOGGER.warn("{}との通信に失敗しました: {}", host, withoutIpAddresses(causesOf(cause)));
        }
    }

    /** 元の例外までを1行にする. 外から届いた文の改行は除く. */
    private static String causesOf(Exception cause) {
        return Throwables.getCausalChain(cause).stream()
                .map(Throwable::toString)
                .collect(Collectors.joining(", 原因: "))
                .replaceAll("\\p{Cntrl}", " ");
    }

    /** 言語ファイルの文を返す. */
    private static Component reason(String name, Object... details) {
        return Component.translatable(KEY_PREFIX + name, details);
    }

    /** IPアドレスを伏せる. */
    private static String withoutIpAddresses(String message) {
        return IP_ADDRESS.matcher(message).replaceAll("<IP>");
    }
}
