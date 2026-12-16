package dev.sugawa.serverunneedglobalip.forge;

import com.electronwill.nightconfig.core.file.CommentedFileConfig;
import com.electronwill.nightconfig.core.file.FileNotFoundAction;
import com.electronwill.nightconfig.core.io.ParsingException;
import com.electronwill.nightconfig.core.io.WritingException;
import com.electronwill.nightconfig.core.io.WritingMode;
import com.electronwill.nightconfig.toml.TomlFormat;
import dev.sugawa.serverunneedglobalip.core.SugException;
import dev.sugawa.serverunneedglobalip.minecraft.config.ConfigBackup;
import dev.sugawa.serverunneedglobalip.minecraft.config.ConfigFileFailure;
import java.nio.file.Files;
import java.nio.file.Path;
import net.minecraftforge.common.ForgeConfigSpec;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** 設定ファイルの読み込みと補完. 読めないファイルは書き換えない. */
final class ForgeConfigFile {
    /** 警告の出力先. */
    private static final Logger LOGGER = LoggerFactory.getLogger(ForgeConfigFile.class);

    /** 置き換えると権限がumaskどおりに戻り, 他のユーザーに読まれることがあるので, 書くときは上書きする. */
    private static final WritingMode KEEP_PERMISSIONS = WritingMode.REPLACE;

    private ForgeConfigFile() {}

    /**
     * ファイルを読む. 無ければ空として扱う.
     *
     * @param file tomlファイル
     * @return 読んだ内容. 呼び出し側が閉じる
     * @throws SugException tomlとして読めないとき
     */
    static CommentedFileConfig read(Path file) throws SugException {
        return load(open(file));
    }

    /**
     * ファイルを読み直し, 項目の値を書く. 他の項目, コメント, 順番, 権限は残す.
     *
     * @param file tomlファイル
     * @param name 項目名
     * @param value 書く値
     * @throws SugException tomlとして読めないか, 書けないとき
     */
    static void save(Path file, String name, Object value) throws SugException {
        try (CommentedFileConfig config = load(open(file))) {
            config.set(name, value);
            config.save();
        } catch (WritingException e) {
            throw new SugException(
                    file + " could not be written: " + ConfigFileFailure.reasonOf(e), e);
        }
    }

    /**
     * 欠けた項目などをForgeConfigSpecで直し, 直したら権限を残してファイルに書く. 元のファイルは.bakに残す. 書けなければ警告を出して続ける.
     *
     * @param spec 項目の定義
     * @param config 読んだ内容
     */
    static void correct(ForgeConfigSpec spec, CommentedFileConfig config) {
        if (Files.exists(config.getNioPath()) && !spec.isCorrect(config)) {
            ConfigBackup.backUp(config.getNioPath());
        }
        try {
            spec.setConfig(config);
        } catch (WritingException e) {
            LOGGER.warn(
                    "{} could not be written: {}. Continuing with the values read and the defaults.",
                    config.getNioPath(),
                    ConfigFileFailure.reasonOf(e));
        }
    }

    /** ファイルを読む. 読めなければ閉じる. */
    private static CommentedFileConfig load(CommentedFileConfig config) throws SugException {
        try {
            config.load();
            return config;
        } catch (ParsingException | WritingException e) {
            config.close();
            throw new SugException(
                    config.getNioPath()
                            + " could not be read as TOML (UTF-8 without BOM): "
                            + ConfigFileFailure.reasonOf(e),
                    e);
        }
    }

    /** Forgeの標準と同じ形式で, 監視と自動保存をしないConfigを作る. */
    private static CommentedFileConfig open(Path file) {
        return CommentedFileConfig.builder(file, TomlFormat.instance())
                .sync()
                .preserveInsertionOrder()
                .writingMode(KEEP_PERMISSIONS)
                .onFileNotFound(FileNotFoundAction.READ_NOTHING)
                .build();
    }
}
