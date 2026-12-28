package dev.sugawa.serverunneedglobalip.core.server;

import dev.sugawa.serverunneedglobalip.core.srvus.SrvUsAddresses;
import dev.sugawa.serverunneedglobalip.core.srvus.SrvUsException;
import java.net.InetSocketAddress;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;

/** Collects notifications. */
final class RecordingListener implements SugServerListener {
    final BlockingQueue<InetSocketAddress> httpListening = new LinkedBlockingQueue<>();
    final BlockingQueue<Exception> serverInfoFailures = new LinkedBlockingQueue<>();
    final BlockingQueue<InetSocketAddress> failedClients = new LinkedBlockingQueue<>();
    final BlockingQueue<String> srvUsEvents = new LinkedBlockingQueue<>();

    @Override
    public void onHttpModeStarted(InetSocketAddress listening) {
        httpListening.add(listening);
    }

    @Override
    public void onServerInfoFailed(Exception cause) {
        serverInfoFailures.add(cause);
    }

    @Override
    public void onConnectFailed(InetSocketAddress client, Exception cause) {
        failedClients.add(client);
    }

    @Override
    public void onKeySaveFailed(String key, Exception cause) {
        srvUsEvents.add("key not saved: " + key);
    }

    @Override
    public void onPublished(SrvUsAddresses addresses) {
        srvUsEvents.add("published: " + addresses.hosts());
    }

    @Override
    public void onUserNameMissing(String user, String key) {
        srvUsEvents.add("user name missing: " + user + " " + key);
    }

    @Override
    public void onReconnected() {
        srvUsEvents.add("reconnected");
    }

    @Override
    public void onDisconnected(SrvUsException cause) {
        srvUsEvents.add("disconnected");
    }

    @Override
    public void onHostKeyMismatch(SrvUsException cause) {
        srvUsEvents.add("mismatch");
    }
}
