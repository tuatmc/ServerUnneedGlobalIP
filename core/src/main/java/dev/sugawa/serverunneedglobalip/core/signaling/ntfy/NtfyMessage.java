package dev.sugawa.serverunneedglobalip.core.signaling.ntfy;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

/**
 * Ntfyから届く1行.
 *
 * @param id メッセージのid
 * @param time Ntfyの時計での送信時刻 (秒)
 * @param event 種別
 * @param title タイトル. 無ければ空
 * @param tags タグ
 * @param body 本文. 無ければ空
 */
record NtfyMessage(
        String id, long time, String event, String title, List<String> tags, String body) {
    /** このModの通信であることを示すタイトル. */
    static final String TITLE = "serverunneedglobalipmessage";

    /** 1行のJSONを読む. 読めなければ空. */
    static Optional<NtfyMessage> parse(String line) {
        try {
            JsonObject json = JsonParser.parseString(line).getAsJsonObject();
            return Optional.of(
                    new NtfyMessage(
                            json.get("id").getAsString(),
                            Long.parseLong(json.get("time").getAsString()),
                            json.get("event").getAsString(),
                            textOrEmpty(json, "title"),
                            readTags(json),
                            textOrEmpty(json, "message")));
        } catch (RuntimeException e) {
            return Optional.empty();
        }
    }

    /** 購読の開始を知らせる行か. */
    boolean isOpen() {
        return event.equals("open");
    }

    /** このModの通信で, 指定したタグをすべて持つか. */
    boolean matches(Collection<String> expectedTags) {
        return event.equals("message") && title.equals(TITLE) && tags.containsAll(expectedTags);
    }

    /** 無くてもよい文字列を読む. */
    private static String textOrEmpty(JsonObject json, String key) {
        JsonElement value = json.get(key);
        return value == null ? "" : value.getAsString();
    }

    /** タグを読む. */
    private static List<String> readTags(JsonObject json) {
        List<String> tags = new ArrayList<>();
        if (json.has("tags")) {
            json.getAsJsonArray("tags").forEach(tag -> tags.add(tag.getAsString()));
        }
        return tags;
    }
}
