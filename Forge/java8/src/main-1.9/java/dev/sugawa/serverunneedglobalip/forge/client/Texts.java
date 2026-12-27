package dev.sugawa.serverunneedglobalip.forge.client;

import dev.sugawa.serverunneedglobalip.minecraft.client.Message;
import net.minecraft.client.resources.I18n;

/** Creates texts for the screens. */
final class Texts {
    private Texts() {}

    /** Returns the text of the language files. */
    static String of(Message message) {
        return translate(message.key(), message.details());
    }

    /** Returns the text with the key. The language files of Minecraft before 1.13 keep \n as is. */
    static String translate(String key, Object... details) {
        return I18n.format(key, details).replace("\\n", "\n");
    }
}
