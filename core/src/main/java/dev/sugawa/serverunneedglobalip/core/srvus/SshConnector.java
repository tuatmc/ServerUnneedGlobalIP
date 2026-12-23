package dev.sugawa.serverunneedglobalip.core.srvus;

import com.jcraft.jsch.JSch;
import com.jcraft.jsch.JSchException;
import com.jcraft.jsch.Logger;
import java.nio.file.Path;
import java.util.function.Supplier;

/** Factory of connections to srv.us with the same key and user name. */
final class SshConnector implements Supplier<SrvUsConnection> {
    /** Name sent when no user name is specified. */
    private static final String NO_USER = "nomatch";

    /** jsch instance that holds the key and the host key. */
    private final JSch jsch;

    /** Host key of srv.us. */
    private final HostKeys hostKeys;

    /** User name sent to srv.us. */
    private final String user;

    /** HTTP port to expose. */
    private final int httpPort;

    private SshConnector(JSch jsch, HostKeys hostKeys, String user, int httpPort) {
        this.jsch = jsch;
        this.hostKeys = hostKeys;
        this.user = user;
        this.httpPort = httpPort;
    }

    /** Reads the key and the host key and creates a connector. {@code user} may be empty. */
    static SshConnector create(Path knownHosts, SshKey key, String user, int httpPort)
            throws SrvUsException {
        JSch jsch = new JSch();
        jsch.setInstanceLogger(new SilentLogger());
        try {
            jsch.addIdentity("KEY", key.privateKey(), null, null);
        } catch (JSchException e) {
            throw new SrvUsException("Could not read the SSH private key");
        }
        return new SshConnector(
                jsch, HostKeys.load(jsch, knownHosts), user.isEmpty() ? NO_USER : user, httpPort);
    }

    /** Creates a connection that is not connected yet. */
    @Override
    public SrvUsConnection get() {
        return new SshConnection(jsch, hostKeys, user, httpPort);
    }

    /**
     * Logger that keeps the contents of this connection out of the log even if another mod changes
     * the global jsch logger.
     */
    private static final class SilentLogger implements Logger {
        /** Logs nothing. */
        @Override
        public boolean isEnabled(int level) {
            return false;
        }

        /** Discards the message. */
        @Override
        public void log(int level, String message) {}
    }
}
