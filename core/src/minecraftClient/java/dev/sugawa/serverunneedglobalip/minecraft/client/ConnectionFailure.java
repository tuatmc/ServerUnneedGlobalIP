package dev.sugawa.serverunneedglobalip.minecraft.client;

import com.google.common.base.Throwables;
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

/**
 * Shows the reason for a failure on the screen and in the log. The IP addresses of the user and the
 * peer are not shown.
 */
final class ConnectionFailure {
    /** Logger. */
    private static final Logger LOGGER = LoggerFactory.getLogger(ConnectionFailure.class);

    /** Prefix of the keys for the reason texts. */
    private static final String KEY_PREFIX = "serverunneedglobalip.error.";

    /** IPv4 address that may include a port. */
    private static final Pattern IP_ADDRESS =
            Pattern.compile("/?\\d{1,3}(\\.\\d{1,3}){3}(:\\d{1,5})?");

    private ConnectionFailure() {}

    /** Returns the reason to show to the user. */
    static Component describe(Exception cause) {
        return switch (cause) {
            case UnSupportedNATException e -> reason("unsupported_nat");
            case StunConnectionFaildException e -> reason("stun");
            case HelloTimeoutException e -> reason("hello");
            case SignalingLimitException e -> reason("http_limit");
            case ServerInfoNotFoundException e -> reason("server_not_found");
            case ResponseTimeoutException e -> reason("no_response");
            case SignalingException e -> reason("http");
            case InvalidConfigException e -> reason("config", e.getMessage());
            default -> reason("unexpected");
        };
    }

    /** Logs the failure with its causes. Only unexpected exceptions get a stack trace. */
    static void log(String host, Exception cause) {
        if (cause instanceof RuntimeException) {
            String trace = Throwables.getStackTraceAsString(cause);
            LOGGER.error(
                    "Unexpected error while processing {}: {}", host, withoutIpAddresses(trace));
        } else {
            LOGGER.warn(
                    "Failed to communicate with {}: {}", host, withoutIpAddresses(causesOf(cause)));
        }
    }

    /**
     * Puts the exception and its causes on one line. Control characters, such as line breaks in
     * text from outside, become spaces.
     */
    private static String causesOf(Exception cause) {
        return Throwables.getCausalChain(cause).stream()
                .map(Throwable::toString)
                .collect(Collectors.joining(", caused by: "))
                .replaceAll("\\p{Cntrl}", " ");
    }

    /** Returns a text from the language file. */
    private static Component reason(String name, Object... details) {
        return Component.translatable(KEY_PREFIX + name, details);
    }

    /** Masks IP addresses. */
    private static String withoutIpAddresses(String message) {
        return IP_ADDRESS.matcher(message).replaceAll("<IP>");
    }
}
