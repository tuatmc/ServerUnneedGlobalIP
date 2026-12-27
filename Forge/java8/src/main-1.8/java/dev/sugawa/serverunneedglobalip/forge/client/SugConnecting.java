package dev.sugawa.serverunneedglobalip.forge.client;

import dev.sugawa.serverunneedglobalip.core.client.TargetServer;
import dev.sugawa.serverunneedglobalip.minecraft.client.Message;
import dev.sugawa.serverunneedglobalip.minecraft.client.SugConnector;
import java.net.InetSocketAddress;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiDisconnected;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.multiplayer.GuiConnecting;
import net.minecraft.util.ChatComponentText;

/**
 * Shown instead of the vanilla screen until the destination is decided. Looks the same, and also
 * ignores Escape.
 */
final class SugConnecting extends GuiScreen {
    /** Distance of the text from the middle of the screen. */
    private static final int TEXT_OFFSET = -50;

    /** Color of the text. */
    private static final int WHITE = 0xFFFFFF;

    /** Vanilla screen. It already began to connect to the host itself. */
    private final GuiConnecting replaced;

    /** Host name of the server. */
    private final String host;

    /** Connection by this mod. Null until the screen is shown. */
    private SugConnector connector;

    /** Key of the text to show. The connection thread changes it. */
    private volatile String status = "serverunneedglobalip.connect.checking";

    /** Destination for Minecraft. The connection thread sets it. Null until it is decided. */
    private volatile InetSocketAddress destination;

    /** Whether Minecraft does not connect yet, and the player did not cancel. */
    private volatile boolean preparing = true;

    private SugConnecting(GuiConnecting replaced, String host) {
        this.replaced = replaced;
        this.host = host;
    }

    /** Stops the vanilla screen, so that it shows no failure, and returns the one to show. */
    static SugConnecting insteadOf(GuiConnecting vanilla) {
        vanilla.cancel = true;
        String host = Minecraft.getMinecraft().getCurrentServerData().serverIP;
        return new SugConnecting(vanilla, host);
    }

    /** Returns whether this screen still looks for the destination. */
    boolean isPreparing() {
        return preparing;
    }

    /** Also called when the size of the window changes. */
    @Override
    @SuppressWarnings("unchecked")
    public void initGui() {
        buttonList.clear();
        buttonList.add(
                new GuiButton(0, width / 2 - 100, height / 4 + 132, Texts.translate("gui.cancel")));
        if (connector == null) {
            connector = connector();
            connector.start();
        }
    }

    /** Creates the connection. */
    private SugConnector connector() {
        return new SugConnector(
                new TargetServer(host, Optional.empty()),
                mc::addScheduledTask,
                () -> status = "connect.connecting",
                decided -> destination = decided,
                this::showFailure);
    }

    /** Shows the same screen as when a vanilla connection fails. */
    private void showFailure(Message reason) {
        preparing = false;
        mc.displayGuiScreen(
                new GuiDisconnected(
                        replaced.previousGuiScreen,
                        "connect.failed",
                        new ChatComponentText(Texts.of(reason))));
    }

    /** Returns to the screen before this one. */
    @Override
    protected void actionPerformed(GuiButton button) {
        mc.displayGuiScreen(replaced.previousGuiScreen);
    }

    /** Does not close the screen on Escape. */
    @Override
    protected void keyTyped(char typedChar, int keyCode) {}

    /** Continues with the vanilla connection once the destination is decided. */
    @Override
    public void updateScreen() {
        closeReplacedConnection();
        if (preparing && destination != null) {
            preparing = false;
            mc.displayGuiScreen(new RelayConnecting(replaced.previousGuiScreen, mc, destination));
        }
    }

    /** Cancels the connection, and closes the relay if Minecraft does not connect to it. */
    @Override
    public void onGuiClosed() {
        closeReplacedConnection();
        if (connector != null) {
            connector.cancel();
        }
        if (preparing && destination != null) {
            SugConnector.discard(destination);
        }
        preparing = false;
    }

    /** Draws the text at the place of the vanilla one. */
    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        drawDefaultBackground();
        drawCenteredString(
                fontRendererObj,
                Texts.translate(status),
                width / 2,
                height / 2 + TEXT_OFFSET,
                WHITE);
        super.drawScreen(mouseX, mouseY, partialTicks);
    }

    /** Closes the connection of the vanilla screen, which may be made only after a while. */
    private void closeReplacedConnection() {
        if (replaced.networkManager != null && replaced.networkManager.isChannelOpen()) {
            replaced.networkManager.closeChannel(new ChatComponentText("Aborted"));
        }
    }
}
