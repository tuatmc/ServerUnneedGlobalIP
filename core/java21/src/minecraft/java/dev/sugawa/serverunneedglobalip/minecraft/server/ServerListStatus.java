package dev.sugawa.serverunneedglobalip.minecraft.server;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.JsonOps;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.protocol.status.ServerStatus;
import net.minecraft.server.MinecraftServer;

/**
 * Reads the information for the server list in the same form as the JSON that Minecraft returns to
 * a normal status ping. Includes what the loader adds.
 */
final class ServerListStatus {
    /**
     * Maximum number of characters that a normal status ping can carry. Minecraft on the client
     * cannot read more.
     */
    static final int MAX_LENGTH = 32767;

    /** How to convert to JSON. Same as for a normal status ping. */
    private static final DynamicOps<JsonElement> OPS =
            RegistryAccess.EMPTY.createSerializationContext(JsonOps.INSTANCE);

    /** Server to read the information from. */
    private final MinecraftServer minecraft;

    /** Where to report that the information is too large. */
    private final ConsoleReporter console;

    /** Whether it was already reported that the information is too large. */
    private final AtomicBoolean reported = new AtomicBoolean();

    ServerListStatus(MinecraftServer minecraft, ConsoleReporter console) {
        this.minecraft = minecraft;
        this.console = console;
    }

    /**
     * Returns the current information. Empty when Minecraft does not answer normal status pings.
     * Can be called from any thread.
     */
    Optional<String> read() {
        return Optional.ofNullable(minecraft.getStatus())
                .filter(status -> minecraft.repliesToStatus())
                .flatMap(status -> ServerStatus.CODEC.encodeStart(OPS, status).result())
                .flatMap(json -> fit(json.getAsJsonObject()));
    }

    /**
     * Removes only the icon first if the information exceeds the limit. Returns empty if it still
     * exceeds the limit.
     */
    private Optional<String> fit(JsonObject status) {
        String complete = status.toString();
        if (complete.length() <= MAX_LENGTH) {
            return Optional.of(complete);
        }
        status.remove("favicon");
        Optional<String> withoutIcon =
                Optional.of(status.toString()).filter(json -> json.length() <= MAX_LENGTH);
        report(withoutIcon.isPresent());
        return withoutIcon;
    }

    /** Reports what can no longer be shown, only the first time. */
    private void report(boolean onlyIconOmitted) {
        if (!reported.compareAndSet(false, true)) {
            return;
        }
        if (onlyIconOmitted) {
            console.reportIconOmitted();
        } else {
            console.reportStatusOmitted();
        }
    }
}
