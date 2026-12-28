package dev.sugawa.serverunneedglobalip.minecraft.server;

import dev.sugawa.serverunneedglobalip.core.SugException;
import dev.sugawa.serverunneedglobalip.core.signaling.http.HttpPortUnavailableException;
import dev.sugawa.serverunneedglobalip.core.srvus.SrvUsException;
import dev.sugawa.serverunneedglobalip.core.srvus.SshKeyException;
import dev.sugawa.serverunneedglobalip.core.stun.StunConnectionFaildException;
import dev.sugawa.serverunneedglobalip.core.stun.UnSupportedNATException;
import java.io.IOException;
import java.net.BindException;

/** What the server administrator should do when the mod could not start. */
final class StartFailureAdvice {
    private StartFailureAdvice() {}

    /**
     * Chooses by the exception type. A SugException that matches no earlier case is always a config
     * file error.
     */
    static String of(Exception cause) {
        if (cause instanceof UnSupportedNATException) {
            return "Change SUG_PORT in the config to another UDP port."
                    + " If that does not help, change the NAT type of your router to cone"
                    + " NAT, or use a different network";
        }
        if (cause instanceof StunConnectionFaildException) {
            return "Check your internet connection and that a firewall is not blocking UDP."
                    + " If that does not help, change STUN1 and STUN2 in the config to other"
                    + " STUN servers";
        }
        if (cause instanceof HttpPortUnavailableException) {
            return "Change HTTP_PORT in the config to a TCP port that no other program is using";
        }
        if (cause instanceof SshKeyException || cause instanceof SrvUsException) {
            return "Follow the instructions in the reason above";
        }
        if (cause instanceof SugException) {
            return "Fix the config file (serverunneedglobalip-common.toml or"
                    + " serverunneedglobalip-server.toml)";
        }
        if (cause instanceof BindException) {
            return "Change SUG_PORT in the config to a UDP port that no other program is using";
        }
        if (cause instanceof IOException) {
            return "Check your internet connection. If that does not help, set SERVER_IP in the"
                    + " config to the LAN IP address of this machine";
        }
        return "This may be a bug in the mod. Report it to the developer with this log";
    }
}
