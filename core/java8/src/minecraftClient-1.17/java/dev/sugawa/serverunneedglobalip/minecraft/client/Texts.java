package dev.sugawa.serverunneedglobalip.minecraft.client;

import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.TextComponent;
import net.minecraft.network.chat.TranslatableComponent;

/** Creates texts for the screens. The classes of texts differ between Minecraft versions. */
public final class Texts {
    private Texts() {}

    /** Returns the text of the language files. */
    public static MutableComponent of(Message message) {
        return translate(message.key(), message.details());
    }

    /** Returns the text with the key in the language files. */
    public static MutableComponent translate(String key, Object... details) {
        return new TranslatableComponent(key, details);
    }

    /** Returns the text as it is. */
    static MutableComponent literal(String text) {
        return new TextComponent(text);
    }
}
