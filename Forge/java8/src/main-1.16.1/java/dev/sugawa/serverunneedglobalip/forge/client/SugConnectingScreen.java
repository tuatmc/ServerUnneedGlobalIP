package dev.sugawa.serverunneedglobalip.forge.client;

import com.mojang.blaze3d.matrix.MatrixStack;
import dev.sugawa.serverunneedglobalip.core.client.TargetServer;
import dev.sugawa.serverunneedglobalip.minecraft.client.Message;
import dev.sugawa.serverunneedglobalip.minecraft.client.SugConnector;
import java.net.InetSocketAddress;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.chat.NarratorChatListener;
import net.minecraft.client.gui.screen.ConnectingScreen;
import net.minecraft.client.gui.screen.DisconnectedScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.button.Button;
import net.minecraft.client.resources.I18n;
import net.minecraft.util.Util;
import net.minecraft.util.text.TranslationTextComponent;

/**
 * Shown instead of the vanilla connecting screen while this mod prepares the destination. Looks the
 * same as the vanilla one.
 */
final class SugConnectingScreen extends Screen {
    /** Time between two readings of the narrator. */
    private static final long NARRATION_INTERVAL_MILLIS = 2000;

    /** Vanilla screen that is not shown. It already started to connect to the tunnel. */
    private final ConnectingScreen replaced;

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

    /** Time when the narrator read the screen last. */
    private long narratedAt;

    /** Stops the vanilla screen before its connection can fail. Call on the render thread. */
    SugConnectingScreen(ConnectingScreen replaced) {
        super(NarratorChatListener.EMPTY);
        replaced.cancel = true;
        this.replaced = replaced;
        Minecraft client = Minecraft.getInstance();
        connector =
                new SugConnector(
                        new TargetServer(client.getCurrentServerData().serverIP, Optional.empty()),
                        client,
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
    protected void init() {
        addButton(
                new Button(
                        width / 2 - 100,
                        height / 4 + 132,
                        200,
                        20,
                        new TranslationTextComponent("gui.cancel"),
                        button -> minecraft.displayGuiScreen(replaced.previousGuiScreen)));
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
            minecraft.displayGuiScreen(
                    new RelayConnectingScreen(replaced.previousGuiScreen, minecraft, destination));
        }
    }

    /** Cancels the connection when the screen closes, for example on cancel. */
    @Override
    public void removed() {
        closeReplacedConnection();
        connector.cancel();
        if (destination != null && !handedOver) {
            SugConnector.discard(destination);
        }
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return false;
    }

    @Override
    public void render(MatrixStack matrices, int mouseX, int mouseY, float partialTicks) {
        renderBackground(matrices);
        narrate();
        drawCenteredString(
                matrices, font, I18n.format(statusKey), width / 2, height / 2 - 50, 0xFFFFFF);
        super.render(matrices, mouseX, mouseY, partialTicks);
    }

    /** Reads the screen aloud again and again, as the vanilla screen does. */
    private void narrate() {
        long now = Util.milliTime();
        if (now - narratedAt > NARRATION_INTERVAL_MILLIS) {
            narratedAt = now;
            NarratorChatListener.INSTANCE.say(I18n.format("narrator.joining"));
        }
    }

    /** Closes the connection of the vanilla screen, which may be made only after a while. */
    private void closeReplacedConnection() {
        if (replaced.networkManager != null && replaced.networkManager.isChannelOpen()) {
            replaced.networkManager.closeChannel(new TranslationTextComponent("connect.aborted"));
        }
    }

    /** Shows the same screen as when a vanilla connection fails. */
    private void showFailure(Message reason) {
        failed = true;
        minecraft.displayGuiScreen(
                new DisconnectedScreen(
                        replaced.previousGuiScreen,
                        "connect.failed",
                        new TranslationTextComponent(reason.key(), reason.details())));
    }
}
