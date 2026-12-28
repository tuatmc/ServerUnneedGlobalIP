package dev.sugawa.serverunneedglobalip.forge.client;

import dev.sugawa.serverunneedglobalip.core.client.TargetServer;
import dev.sugawa.serverunneedglobalip.minecraft.client.Message;
import dev.sugawa.serverunneedglobalip.minecraft.client.SugConnector;
import java.net.InetSocketAddress;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiConnecting;
import net.minecraft.client.gui.GuiDisconnected;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.resources.I18n;
import net.minecraft.util.text.TextComponentTranslation;

/**
 * Shown instead of the vanilla connecting screen while this mod prepares the destination. Looks the
 * same as the vanilla one.
 */
final class SugConnectingScreen extends GuiScreen {
    /** Vanilla screen that is not shown. It already started to connect to the tunnel. */
    private final GuiConnecting replaced;

    /** Connection by this mod. */
    private final SugConnector connector;

    /** Whether the connection was started. */
    private boolean started;

    /** Key of the displayed status in the language files. The connection thread changes it. */
    private volatile String statusKey = "serverunneedglobalip.connect.checking";

    /** Destination for Minecraft. The connection thread sets it. Null until it is decided. */
    private volatile InetSocketAddress destination;

    /** Whether Minecraft connects to the destination. */
    private boolean handedOver;

    /** Whether the connection failed. */
    private boolean failed;

    /** Stops the vanilla screen before its connection can fail. Call on the render thread. */
    SugConnectingScreen(GuiConnecting replaced) {
        replaced.cancel = true;
        this.replaced = replaced;
        Minecraft client = Minecraft.getInstance();
        connector =
                new SugConnector(
                        new TargetServer(client.getCurrentServerData().serverIP, Optional.empty()),
                        client::addScheduledTask,
                        () -> statusKey = "connect.connecting",
                        decided -> destination = decided,
                        this::showFailure);
    }

    /** Returns whether there is no result yet. */
    boolean isPreparing() {
        return destination == null && !failed;
    }

    /** Starts the connection. Also called when the size of the window changes. */
    @Override
    protected void initGui() {
        addButton(
                new GuiButton(0, width / 2 - 100, height / 4 + 132, I18n.format("gui.cancel")) {
                    @Override
                    public void onClick(double mouseX, double mouseY) {
                        mc.displayGuiScreen(replaced.previousGuiScreen);
                    }
                });
        if (!started) {
            started = true;
            connector.start();
        }
    }

    /** Continues with the vanilla connection once the destination is decided. */
    @Override
    public void tick() {
        closeReplacedConnection();
        if (destination != null) {
            handedOver = true;
            mc.displayGuiScreen(
                    new RelayConnectingScreen(replaced.previousGuiScreen, mc, destination));
        }
    }

    /** Cancels the connection when the screen closes, for example on cancel. */
    @Override
    public void onGuiClosed() {
        closeReplacedConnection();
        connector.cancel();
        if (destination != null && !handedOver) {
            SugConnector.discard(destination);
        }
    }

    @Override
    public boolean allowCloseWithEscape() {
        return false;
    }

    @Override
    public void render(int mouseX, int mouseY, float partialTicks) {
        drawDefaultBackground();
        drawCenteredString(
                fontRenderer, I18n.format(statusKey), width / 2, height / 2 - 50, 0xFFFFFF);
        super.render(mouseX, mouseY, partialTicks);
    }

    /** Closes the connection of the vanilla screen, which may be made only after a while. */
    private void closeReplacedConnection() {
        if (replaced.networkManager != null && replaced.networkManager.isChannelOpen()) {
            replaced.networkManager.closeChannel(new TextComponentTranslation("connect.aborted"));
        }
    }

    /** Shows the same screen as when a vanilla connection fails. */
    private void showFailure(Message reason) {
        failed = true;
        mc.displayGuiScreen(
                new GuiDisconnected(
                        replaced.previousGuiScreen,
                        "connect.failed",
                        new TextComponentTranslation(reason.key(), reason.details())));
    }
}
