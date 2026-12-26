package dev.sugawa.serverunneedglobalip.minecraft.client;

/** Text of the language files. How Minecraft represents it differs between versions. */
public final class Message {
    /** Key in the language files. */
    private final String key;

    /** Values that the text contains. */
    private final Object[] details;

    Message(String key, Object... details) {
        this.key = key;
        this.details = details.clone();
    }

    /** Returns the key in the language files. */
    public String key() {
        return key;
    }

    /** Returns the values that the text contains. */
    public Object[] details() {
        return details.clone();
    }
}
