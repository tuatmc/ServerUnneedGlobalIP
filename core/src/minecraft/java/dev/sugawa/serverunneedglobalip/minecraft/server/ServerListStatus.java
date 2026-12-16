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

/** サーバ一覧に出す情報を, Minecraftが通常の問い合わせで返すJSONと同じ形で読む. ローダーが足す情報も入る. */
final class ServerListStatus {
    /** 通常の問い合わせで送れる文字数の上限. 超えるとクライアントのMinecraftが読めない. */
    static final int MAX_LENGTH = 32767;

    /** JSONへの変換の仕方. 通常の問い合わせと同じ. */
    private static final DynamicOps<JsonElement> OPS =
            RegistryAccess.EMPTY.createSerializationContext(JsonOps.INSTANCE);

    /** 情報を読むサーバ. */
    private final MinecraftServer minecraft;

    /** 大きすぎることの通知先. */
    private final ConsoleReporter console;

    /** 大きすぎることを知らせたか. */
    private final AtomicBoolean reported = new AtomicBoolean();

    ServerListStatus(MinecraftServer minecraft, ConsoleReporter console) {
        this.minecraft = minecraft;
        this.console = console;
    }

    /** 今の情報を返す. Minecraftが通常の問い合わせに答えないときは空. どのスレッドからも呼べる. */
    Optional<String> read() {
        return Optional.ofNullable(minecraft.getStatus())
                .filter(status -> minecraft.repliesToStatus())
                .flatMap(status -> ServerStatus.CODEC.encodeStart(OPS, status).result())
                .flatMap(json -> fit(json.getAsJsonObject()));
    }

    /** 上限を超えていれば, まずアイコンだけを除く. それでも超えれば空にする. */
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

    /** 出せなくなったものを, 最初の1回だけ知らせる. */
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
