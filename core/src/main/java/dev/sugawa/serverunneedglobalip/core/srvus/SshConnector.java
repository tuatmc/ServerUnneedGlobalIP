package dev.sugawa.serverunneedglobalip.core.srvus;

import com.jcraft.jsch.JSch;
import com.jcraft.jsch.JSchException;
import com.jcraft.jsch.Logger;
import java.nio.file.Path;
import java.util.function.Supplier;

/** 同じ鍵とユーザー名で, srv.usへの接続を作る. */
final class SshConnector implements Supplier<SrvUsConnection> {
    /** ユーザー名を指定しないときに送る名前. */
    private static final String NO_USER = "nomatch";

    /** 鍵とホスト鍵を持つjsch. */
    private final JSch jsch;

    /** srv.usのホスト鍵. */
    private final HostKeys hostKeys;

    /** srv.usに送るユーザー名. */
    private final String user;

    /** 公開するHTTPのポート. */
    private final int httpPort;

    private SshConnector(JSch jsch, HostKeys hostKeys, String user, int httpPort) {
        this.jsch = jsch;
        this.hostKeys = hostKeys;
        this.user = user;
        this.httpPort = httpPort;
    }

    /** 鍵とホスト鍵を読んで作る. userは空でもよい. */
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

    /** まだつながっていない接続を作る. */
    @Override
    public SrvUsConnection get() {
        return new SshConnection(jsch, hostKeys, user, httpPort);
    }

    /** 他のModがjsch全体のロガーを変えても, この接続の内容をログに出さない. */
    private static final class SilentLogger implements Logger {
        /** 何も出さない. */
        @Override
        public boolean isEnabled(int level) {
            return false;
        }

        /** 捨てる. */
        @Override
        public void log(int level, String message) {}
    }
}
