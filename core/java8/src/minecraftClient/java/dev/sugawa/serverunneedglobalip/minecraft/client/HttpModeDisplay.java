package dev.sugawa.serverunneedglobalip.minecraft.client;

import dev.sugawa.serverunneedglobalip.core.client.ListedServer;
import java.net.UnknownHostException;

/** Shows the fetched information of a server exposed over https in the server list. */
@FunctionalInterface
public interface HttpModeDisplay {
    /** Shows the information. May run the vanilla status ping again to do so. */
    void show(ListedServer server) throws UnknownHostException;
}
