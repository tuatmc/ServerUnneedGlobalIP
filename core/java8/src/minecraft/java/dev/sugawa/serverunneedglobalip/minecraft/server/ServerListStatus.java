package dev.sugawa.serverunneedglobalip.minecraft.server;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;

/** Reads the information for the server list, and makes it short enough for the client. */
final class ServerListStatus {
    /**
     * Maximum number of characters that a normal status ping can carry. Minecraft on the client
     * cannot read more.
     */
    static final int MAX_LENGTH = 32767;

    /** Server to read the information from. */
    private final RunningServer minecraft;

    /** Where to report that the information is too large. */
    private final ConsoleReporter console;

    /** Whether it was already reported that the information is too large. */
    private final AtomicBoolean reported = new AtomicBoolean();

    ServerListStatus(RunningServer minecraft, ConsoleReporter console) {
        this.minecraft = minecraft;
        this.console = console;
    }

    /**
     * Returns the current information. Empty when Minecraft does not answer normal status pings.
     * Can be called from any thread.
     */
    Optional<String> read() {
        return minecraft.status().flatMap(this::fit);
    }

    /**
     * Removes only the icon first if the information exceeds the limit. Returns empty if it still
     * exceeds the limit.
     */
    private Optional<String> fit(String complete) {
        if (complete.length() <= MAX_LENGTH) {
            return Optional.of(complete);
        }
        JsonObject status = new Gson().fromJson(complete, JsonObject.class);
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
