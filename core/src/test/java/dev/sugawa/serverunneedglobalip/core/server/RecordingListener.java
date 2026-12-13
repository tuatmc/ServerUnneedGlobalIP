package dev.sugawa.serverunneedglobalip.core.server;

import java.net.InetSocketAddress;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;

/** 通知を溜める. */
final class RecordingListener implements SugServerListener {
    final BlockingQueue<String> addresses = new LinkedBlockingQueue<>();
    final BlockingQueue<InetSocketAddress> httpListening = new LinkedBlockingQueue<>();
    final BlockingQueue<Exception> serverInfoFailures = new LinkedBlockingQueue<>();
    final BlockingQueue<InetSocketAddress> failedClients = new LinkedBlockingQueue<>();

    @Override
    public void onAddressDecided(String address) {
        addresses.add(address);
    }

    @Override
    public void onTopicSaveFailed(Exception cause) {
        throw new AssertionError(cause);
    }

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
}
