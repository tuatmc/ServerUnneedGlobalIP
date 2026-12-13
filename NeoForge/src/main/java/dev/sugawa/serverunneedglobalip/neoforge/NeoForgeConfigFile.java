package dev.sugawa.serverunneedglobalip.neoforge;

import com.electronwill.nightconfig.core.file.CommentedFileConfig;
import com.electronwill.nightconfig.core.file.FileNotFoundAction;
import com.electronwill.nightconfig.core.io.ParsingException;
import com.electronwill.nightconfig.core.io.WritingException;
import com.electronwill.nightconfig.core.io.WritingMode;
import com.electronwill.nightconfig.toml.TomlFormat;
import dev.sugawa.serverunneedglobalip.core.SugException;
import java.nio.file.Path;

/** NeoForgeの管理を通さずに, 設定ファイルに値を書く. */
final class NeoForgeConfigFile {
    /** 置き換えると権限がumaskどおりに戻り, TOPICを他のユーザーに読まれることがあるので, 上書きする. */
    private static final WritingMode KEEP_PERMISSIONS = WritingMode.REPLACE;

    private NeoForgeConfigFile() {}

    /**
     * ファイルを読み直し, 項目の値を書く. 他の項目, コメント, 順番, 権限は残す.
     *
     * @param file tomlファイル
     * @param name 項目名
     * @param value 書く値
     * @throws SugException tomlとして読めないか, 書けないとき
     */
    static void save(Path file, String name, Object value) throws SugException {
        try (CommentedFileConfig config = open(file)) {
            load(config);
            config.set(name, value);
            config.save();
        } catch (WritingException e) {
            throw new SugException(file + "に書き込めません: " + reasonOf(e), e);
        }
    }

    /** ファイルを読む. 読めないファイルは書き換えない. */
    private static void load(CommentedFileConfig config) throws SugException {
        try {
            config.load();
        } catch (ParsingException e) {
            throw new SugException(
                    config.getNioPath() + "をtoml (BOMなしのUTF-8) として読めません: " + reasonOf(e), e);
        }
    }

    /** 監視と自動保存をしないConfigを作る. */
    private static CommentedFileConfig open(Path file) {
        return CommentedFileConfig.builder(file, TomlFormat.instance())
                .sync()
                .preserveInsertionOrder()
                .writingMode(KEEP_PERMISSIONS)
                .onFileNotFound(FileNotFoundAction.READ_NOTHING)
                .build();
    }

    /** 原因があれば原因の内容を, 無ければ例外のメッセージを返す. */
    private static String reasonOf(RuntimeException e) {
        return e.getCause() == null ? e.getMessage() : e.getCause().toString();
    }
}
