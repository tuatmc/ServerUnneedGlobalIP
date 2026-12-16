package dev.sugawa.serverunneedglobalip.core.srvus;

import com.jcraft.jsch.ChannelShell;
import com.jcraft.jsch.JSch;
import com.jcraft.jsch.JSchException;
import com.jcraft.jsch.JSchHostKeyException;
import com.jcraft.jsch.Session;
import com.jcraft.jsch.SocketFactory;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.time.Duration;

/**
 * srv.usへの1回のSSHの接続. shellを開いてHTTPの待ち受けへの転送を要求し, shellの出力からアドレスを読む.
 *
 * <p>切るときはソケットを閉じるだけにする. jschの{@code disconnect}は書き込みで止まることがある. 残りはjschの受信のスレッドが片付ける.
 */
final class SshConnection implements SrvUsConnection {
    /** 接続先. */
    static final String HOST = "srv.us";

    /** 接続先のポート. */
    private static final int PORT = 22;

    /** つながるまでと, アドレスを受け取るまでに待つ時間. */
    private static final Duration TIMEOUT = Duration.ofSeconds(10);

    /** 何も届かないときに確かめるまでの時間. srv.usは5秒ごとに送ってくる. 2回続けて届かなければ切れたとみなす. */
    private static final Duration KEEPALIVE_INTERVAL = Duration.ofSeconds(10);

    /** srv.usで公開するポート. URLの番号になる. */
    private static final int REMOTE_PORT = 1;

    /** 鍵とホスト鍵を持つjsch. */
    private final JSch jsch;

    /** srv.usのホスト鍵. */
    private final HostKeys hostKeys;

    /** srv.usに送るユーザー名. */
    private final String user;

    /** 公開するHTTPのポート. */
    private final int httpPort;

    /** srv.usへのソケット. 先に作っておき, 接続の途中でも閉じられるようにする. */
    private final Socket socket = new Socket();

    /** HTTPの待ち受けへのソケット. */
    private final HttpSockets httpSockets = new HttpSockets();

    /** shellの出力. */
    private final ShellOutput output = new ShellOutput();

    SshConnection(JSch jsch, HostKeys hostKeys, String user, int httpPort) {
        this.jsch = jsch;
        this.hostKeys = hostKeys;
        this.user = user;
        this.httpPort = httpPort;
    }

    /** つないで公開する. */
    @Override
    public SrvUsAddresses open() throws SrvUsException {
        try {
            Session session = connect();
            openShell(session);
            requestForwarding(session);
        } catch (JSchHostKeyException e) {
            throw hostKeys.mismatch();
        } catch (JSchException | RuntimeException e) {
            throw new SrvUsException(FailureReason.of(e));
        }
        return output.awaitAddresses(TIMEOUT);
    }

    /** 切れるまで待つ. */
    @Override
    public void awaitDisconnected() {
        output.awaitClosed();
    }

    /** ソケットを閉じ, 待っているスレッドを起こす. */
    @Override
    public void close() {
        closeQuietly(socket);
        httpSockets.close();
        output.close();
    }

    /** 失敗を無視して閉じる. */
    static void closeQuietly(Socket socket) {
        try {
            socket.close();
        } catch (IOException e) {
            // 閉じる途中の失敗でできることは無い
        }
    }

    /** SSHでつなぐ. ホスト鍵は認証の前に保存されるので, 失敗しても知らせる. */
    private Session connect() throws JSchException {
        boolean known = hostKeys.isKnown();
        Session session = jsch.getSession(user, HOST, PORT);
        session.setConfig("StrictHostKeyChecking", known ? "yes" : "no");
        session.setConfig("PreferredAuthentications", "publickey");
        session.setSocketFactory(new SshSocketFactory());
        session.setDaemonThread(true);
        session.setServerAliveInterval((int) KEEPALIVE_INTERVAL.toMillis());
        session.setServerAliveCountMax(1);
        try {
            session.connect((int) TIMEOUT.toMillis());
        } finally {
            if (!known && hostKeys.isKnown()) {
                hostKeys.reportAccepted();
            }
        }
        return session;
    }

    /** shellを開く. 1秒以内に転送を要求しないと切られるので, shellの要求の返事を待つ{@code connect(int)}とptyは使わない. */
    private void openShell(Session session) throws JSchException {
        ChannelShell shell = (ChannelShell) session.openChannel("shell");
        shell.setPty(false);
        shell.setOutputStream(output);
        shell.connect();
    }

    /** HTTPの待ち受けへの転送を要求する. jschは返事が届くとこのスレッドをinterruptするので, 状態を戻す. */
    private void requestForwarding(Session session) throws JSchException {
        try {
            session.setPortForwardingR(
                    "localhost", REMOTE_PORT, "127.0.0.1", httpPort, httpSockets);
        } finally {
            Thread.interrupted();
        }
    }

    /** 用意したソケットでsrv.usにつなぐ. */
    private final class SshSocketFactory implements SocketFactory {
        /** つなぐ. */
        @Override
        public Socket createSocket(String host, int port) throws IOException {
            socket.connect(new InetSocketAddress(host, port), (int) TIMEOUT.toMillis());
            return socket;
        }

        /** ソケットから読む. */
        @Override
        public InputStream getInputStream(Socket connected) throws IOException {
            return connected.getInputStream();
        }

        /** ソケットに書く. */
        @Override
        public OutputStream getOutputStream(Socket connected) throws IOException {
            return connected.getOutputStream();
        }
    }
}
