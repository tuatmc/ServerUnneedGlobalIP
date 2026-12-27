package dev.sugawa.serverunneedglobalip.forge.client;

import dev.sugawa.serverunneedglobalip.minecraft.client.Message;
import net.minecraft.util.text.IFormattableTextComponent;
import net.minecraft.util.text.StringTextComponent;
import net.minecraft.util.text.TranslationTextComponent;

/** Creates texts for the screens. The classes of texts differ between Minecraft versions. */
public final class Texts {
    private Texts() {}

    /** Returns the text of the language files. */
    public static IFormattableTextComponent of(Message message) {
        return translate(message.key(), message.details());
    }

    /** Returns the text with the key in the language files. */
    public static IFormattableTextComponent translate(String key, Object... details) {
        return new TranslationTextComponent(key, details);
    }

    /** Returns the text as it is. */
    static IFormattableTextComponent literal(String text) {
        return new StringTextComponent(text);
    }
}
