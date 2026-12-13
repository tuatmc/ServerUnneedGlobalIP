package dev.sugawa.serverunneedglobalip.forge;

import com.electronwill.nightconfig.core.file.CommentedFileConfig;
import com.electronwill.nightconfig.core.file.FileNotFoundAction;
import com.electronwill.nightconfig.core.io.ParsingException;
import com.electronwill.nightconfig.core.io.WritingException;
import com.electronwill.nightconfig.core.io.WritingMode;
import com.electronwill.nightconfig.toml.TomlFormat;
import dev.sugawa.serverunneedglobalip.core.SugException;
import java.nio.file.Files;
import java.nio.file.Path;
import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.fml.config.ConfigFileTypeHandler;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** 設定ファイルの読み込みと補完. 読めないファイルは書き換えない. */
final class ForgeConfigFile {
    /** 警告の出力先. */
    private static final Logger LOGGER = LoggerFactory.getLogger(ForgeConfigFile.class);

    private ForgeConfigFile() {}

    /**
     * ファイルを読む. 無ければ空として扱う.
     *
     * @param file tomlファイル
     * @return 読んだ内容. 呼び出し側が閉じる
     * @throws SugException tomlとして読めないとき
     */
    static CommentedFileConfig read(Path file) throws SugException {
        CommentedFileConfig config = open(file);
        try {
            config.load();
            return config;
        } catch (ParsingException | WritingException e) {
            config.close();
            throw new SugException(file + "をtoml (BOMなしのUTF-8) として読めません: " + reasonOf(e), e);
        }
    }

    /**
     * 欠けた項目などをForgeConfigSpecで直し, 直したらファイルに書く. 元のファイルは.bakに残す. 書けなければ警告を出して続ける.
     *
     * @param spec 項目の定義
     * @param config 読んだ内容
     */
    static void correct(ForgeConfigSpec spec, CommentedFileConfig config) {
        if (Files.exists(config.getNioPath()) && !spec.isCorrect(config)) {
            ConfigFileTypeHandler.backUpConfig(config);
        }
        try {
            spec.setConfig(config);
        } catch (WritingException e) {
            LOGGER.warn("{}に書き込めません: {}. 読めた値とデフォルトの値で続けます", config.getNioPath(), reasonOf(e));
        }
    }

    /** Forgeの標準と同じ形式で, 監視と自動保存をしないConfigを作る. */
    private static CommentedFileConfig open(Path file) {
        return CommentedFileConfig.builder(file, TomlFormat.instance())
                .sync()
                .preserveInsertionOrder()
                .writingMode(WritingMode.REPLACE_ATOMIC)
                .onFileNotFound(FileNotFoundAction.READ_NOTHING)
                .build();
    }

    /** 原因があれば原因の内容を, 無ければ例外のメッセージを返す. */
    private static String reasonOf(RuntimeException e) {
        return e.getCause() == null ? e.getMessage() : e.getCause().toString();
    }
}
