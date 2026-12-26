package dev.sugawa.serverunneedglobalip.minecraft.client;

import com.google.common.base.Throwables;
import dev.sugawa.serverunneedglobalip.core.LogText;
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
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * Shows the reason for a failure on the screen and in the log. The IP addresses of the user and the
 * peer are not shown.
 */
public final class ConnectionFailure {
    /** Logger. */
    private static final Logger LOGGER = LogManager.getLogger(ConnectionFailure.class);

    /** Prefix of the keys for the reason texts. */
    private static final String KEY_PREFIX = "serverunneedglobalip.error.";

    /** IPv4 address that may include a port. */
    private static final Pattern IP_ADDRESS =
            Pattern.compile("/?\\d{1,3}(\\.\\d{1,3}){3}(:\\d{1,5})?");

    private ConnectionFailure() {}

    /** Returns the reason to show to the user. */
    public static Message describe(Exception cause) {
        if (cause instanceof UnSupportedNATException) {
            return reason("unsupported_nat");
        }
        if (cause instanceof StunConnectionFaildException) {
            return reason("stun");
        }
        if (cause instanceof HelloTimeoutException) {
            return reason("hello");
        }
        if (cause instanceof SignalingLimitException) {
            return reason("http_limit");
        }
        if (cause instanceof ServerInfoNotFoundException) {
            return reason("server_not_found");
        }
        if (cause instanceof ResponseTimeoutException) {
            return reason("no_response");
        }
        if (cause instanceof SignalingException) {
            return reason("http");
        }
        if (cause instanceof InvalidConfigException) {
            return reason("config", cause.getMessage());
        }
        return reason("unexpected");
    }

    /** Logs the failure with its causes. Only unexpected exceptions get a stack trace. */
    public static void log(String host, Exception cause) {
        if (cause instanceof RuntimeException) {
            String trace = Throwables.getStackTraceAsString(cause);
            LOGGER.error(messageOf("Unexpected error while processing ", host, trace));
        } else {
            LOGGER.warn(messageOf("Failed to communicate with ", host, causesOf(cause)));
        }
    }

    /** Makes the values from outside safe for the log. */
    private static String messageOf(String event, String host, String reason) {
        return event + LogText.of(host) + ": " + LogText.of(withoutIpAddresses(reason));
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
    private static Message reason(String name, Object... details) {
        return new Message(KEY_PREFIX + name, details);
    }

    /** Masks IP addresses. */
    private static String withoutIpAddresses(String message) {
        return IP_ADDRESS.matcher(message).replaceAll("<IP>");
    }
}
