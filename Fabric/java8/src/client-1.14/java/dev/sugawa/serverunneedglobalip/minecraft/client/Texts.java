package dev.sugawa.serverunneedglobalip.minecraft.client;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TranslatableComponent;

/** Creates texts for the screens. The classes of texts differ between Minecraft versions. */
public final class Texts {
    private Texts() {}

    /** Returns the text of the language files. */
    public static Component of(Message message) {
        return translate(message.key(), message.details());
    }

    /** Returns the text with the key in the language files. */
    public static Component translate(String key, Object... details) {
        return new TranslatableComponent(key, details);
    }
}
