package dev.sugawa.serverunneedglobalip.core.signaling.ntfy;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.sugawa.serverunneedglobalip.core.signaling.GameVersion;
import dev.sugawa.serverunneedglobalip.core.signaling.ServerInfo;
import dev.sugawa.serverunneedglobalip.core.signaling.SignalingException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** serverinfoの本文の変換. */
final class ServerInfoJson {
    /** 本文の上限. 4096バイト以上は添付ファイルに変わる. */
    static final int MAX_BYTES = 4095;

    /** 装飾コードの先頭の文字. */
    private static final char FORMATTING_PREFIX = '§';

    /** ログ. */
    private static final Logger LOGGER = LoggerFactory.getLogger(ServerInfoJson.class);

    private ServerInfoJson() {}

    /** 本文にする. 上限を超えるときはMOTDの末尾を削る. */
    static String encode(ServerInfo info) throws SignalingException {
        String json = toJson(info, info.motd());
        if (fits(json)) {
            return json;
        }
        String shortened = toJson(info, longestFittingMotd(info));
        if (!fits(shortened)) {
            throw new SignalingException("serverinfoが" + MAX_BYTES + "バイトに収まりません");
        }
        LOGGER.warn("MOTDが長いため, 末尾を削ってNtfyに送ります");
        return shortened;
    }

    /** 本文を読む. */
    static ServerInfo decode(String body) throws SignalingException {
        try {
            JsonObject json = JsonParser.parseString(body).getAsJsonObject();
            return new ServerInfo(
                    readEndpoint(json, "server"),
                    readEndpoint(json, "server_lan"),
                    textOr(json, "motd", ""),
                    readVersion(json));
        } catch (RuntimeException e) {
            throw new SignalingException("serverinfoを読めません", e);
        }
    }

    /** JSONにする. */
    private static String toJson(ServerInfo info, String motd) {
        JsonObject version = new JsonObject();
        version.addProperty("name", info.version().name());
        version.addProperty("protocol", info.version().protocol());
        JsonObject json = new JsonObject();
        json.addProperty("server", Ipv4Endpoint.format(info.global()));
        json.addProperty("server_lan", Ipv4Endpoint.format(info.lan()));
        json.addProperty("motd", motd);
        json.add("version", version);
        return json.toString();
    }

    /** 上限に収まるか. */
    private static boolean fits(String json) {
        return json.getBytes(StandardCharsets.UTF_8).length <= MAX_BYTES;
    }

    /** 上限に収まる最長のMOTDを二分探索で求める. */
    private static String longestFittingMotd(ServerInfo info) {
        String motd = info.motd();
        int fitting = 0;
        int tooLong = motd.codePointCount(0, motd.length());
        while (tooLong - fitting > 1) {
            int middle = (fitting + tooLong) >>> 1;
            if (fits(toJson(info, firstCodePoints(motd, middle)))) {
                fitting = middle;
            } else {
                tooLong = middle;
            }
        }
        return withoutBrokenFormatting(firstCodePoints(motd, fitting));
    }

    /** 先頭から指定したコードポイント数を取る. */
    private static String firstCodePoints(String text, int count) {
        return text.substring(0, text.offsetByCodePoints(0, count));
    }

    /** 装飾コードの途中で切れた末尾を除く. */
    private static String withoutBrokenFormatting(String motd) {
        int end = motd.length();
        while (end > 0 && motd.charAt(end - 1) == FORMATTING_PREFIX) {
            end--;
        }
        return motd.substring(0, end);
    }

    /** 必須のアドレスを読む. */
    private static InetSocketAddress readEndpoint(JsonObject json, String key) {
        return Ipv4Endpoint.parse(json.get(key).getAsString()).orElseThrow();
    }

    /** バージョンを読む. 無ければ不明とする. */
    private static GameVersion readVersion(JsonObject json) {
        if (isMissing(json.get("version"))) {
            return new GameVersion("", 0);
        }
        JsonObject version = json.getAsJsonObject("version");
        return new GameVersion(
                textOr(version, "name", ""), Integer.parseInt(textOr(version, "protocol", "0")));
    }

    /** 無くてもよい値を文字列で読む. */
    private static String textOr(JsonObject json, String key, String fallback) {
        JsonElement value = json.get(key);
        return isMissing(value) ? fallback : value.getAsString();
    }

    /** 値が無いか. */
    private static boolean isMissing(JsonElement value) {
        return value == null || value.isJsonNull();
    }
}
