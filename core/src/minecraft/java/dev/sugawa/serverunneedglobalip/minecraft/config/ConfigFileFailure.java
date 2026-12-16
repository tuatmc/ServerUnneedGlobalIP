package dev.sugawa.serverunneedglobalip.minecraft.config;

import com.electronwill.nightconfig.core.io.ParsingException;
import java.util.regex.Pattern;

/** 設定ファイルを読み書きできなかった理由の文. */
public final class ConfigFileFailure {
    /** KEYに貼られた秘密鍵の中身でありうる, Base64の長い文字列. */
    private static final Pattern KEY_MATERIAL = Pattern.compile("[A-Za-z0-9+/=]{40,}");

    private ConfigFileFailure() {}

    /**
     * 原因があれば原因の内容を, 無ければ例外の文を返す. tomlの誤りの文はファイルの中身を含むので, 秘密鍵でありうる部分を省く.
     *
     * @param e Night Configかファイルの読み書きの例外
     * @return ログに出せる文
     */
    public static String reasonOf(Exception e) {
        if (e.getCause() != null) {
            return e.getCause().toString();
        }
        return e instanceof ParsingException
                ? KEY_MATERIAL.matcher(e.getMessage()).replaceAll("(omitted)")
                : e.getMessage();
    }
}
