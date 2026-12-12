package dev.sugawa.serverunneedglobalip.minecraft.client;

import dev.sugawa.serverunneedglobalip.core.client.SugClient;

/** Minecraftの画面が使う, 1つだけの{@link SugClient}. */
public final class SugClientHolder {
    /** 起動時に渡されたクライアント. */
    private static volatile SugClient client;

    private SugClientHolder() {}

    /** Modの入口で1回だけ呼ぶ. Minecraftの終了まで使うので閉じない. */
    public static void initialize(SugClient sugClient) {
        client = sugClient;
    }

    /** 渡されたクライアントを返す. */
    static SugClient get() {
        return client;
    }
}
