package dev.sugawa.serverunneedglobalip.minecraft.client;

import dev.sugawa.serverunneedglobalip.core.SugException;
import dev.sugawa.serverunneedglobalip.core.client.TargetServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.util.concurrent.Executor;
import java.util.function.Consumer;
import net.minecraft.network.chat.Component;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * One connection to a server that this mod connects to. After it is cancelled, it neither connects
 * nor shows an error even if a result arrives.
 */
public final class SugConnector {
    /** Logger. */
    private static final Logger LOGGER = LoggerFactory.getLogger(SugConnector.class);

    /** Server to connect to. */
    private final TargetServer server;

    /** Render thread. */
    private final Executor renderThread;

    /** Called on the connection thread when the destination is decided. */
    private final Consumer<InetSocketAddress> onConnected;

    /** Called on the render thread on failure. */
    private final Consumer<Component> onFailed;

    /** Connection thread. */
    private final Thread thread;

    /** Whether the connection was cancelled. */
    private boolean cancelled;

    /**
     * Prepares the connection.
     *
     * @param server server to connect to
     * @param renderThread render thread
     * @param onNatChecked called on the connection thread when the NAT check succeeds
     * @param onConnected called on the connection thread when the destination for Minecraft is
     *     decided
     * @param onFailed called on the render thread with the reason on failure
     */
    public SugConnector(
            TargetServer server,
            Executor renderThread,
            Runnable onNatChecked,
            Consumer<InetSocketAddress> onConnected,
            Consumer<Component> onFailed) {
        this.server = server;
        this.renderThread = renderThread;
        this.onConnected = onConnected;
        this.onFailed = onFailed;
        thread =
                Thread.ofPlatform()
                        .name("sug-connector")
                        .daemon()
                        .unstarted(() -> connect(onNatChecked));
    }

    /** Starts the connection. */
    public void start() {
        thread.start();
    }

    /** Cancels the connection. Does nothing once there is a result. */
    public void cancel() {
        synchronized (this) {
            cancelled = true;
        }
        thread.interrupt();
    }

    /** Waits for the result and reports it. */
    private void connect(Runnable onNatChecked) {
        try {
            InetSocketAddress destination = SugClientHolder.get().connect(server, onNatChecked);
            if (!runUnlessCancelled(() -> onConnected.accept(destination))) {
                discard(destination);
            }
        } catch (SugException | IOException | RuntimeException e) {
            fail(e);
        }
    }

    /** Reports the failure. */
    private void fail(Exception cause) {
        if (runUnlessCancelled(() -> ConnectionFailure.log(server.host(), cause))) {
            Component reason = ConnectionFailure.describe(cause);
            renderThread.execute(() -> runUnlessCancelled(() -> onFailed.accept(reason)));
        }
    }

    /**
     * Runs the action unless cancelled, without overlapping with {@link #cancel}. Returns true only
     * if it ran.
     */
    private synchronized boolean runUnlessCancelled(Runnable action) {
        if (!cancelled) {
            action.run();
            return true;
        }
        return false;
    }

    /**
     * Connects to a relay that is no longer needed and disconnects at once, so that it closes
     * without waiting for its listen timeout.
     */
    private static void discard(InetSocketAddress destination) {
        if (!destination.getAddress().isLoopbackAddress()) {
            return;
        }
        try {
            new Socket(destination.getAddress(), destination.getPort()).close();
        } catch (IOException e) {
            LOGGER.debug("The relay is already closed", e);
        }
    }
}
