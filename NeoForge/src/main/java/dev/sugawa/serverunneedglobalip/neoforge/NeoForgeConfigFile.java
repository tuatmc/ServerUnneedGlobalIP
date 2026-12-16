package dev.sugawa.serverunneedglobalip.neoforge;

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
import net.neoforged.neoforge.common.ModConfigSpec;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** NeoForgeの管理を通さずに, 設定ファイルに値を書く. */
final class NeoForgeConfigFile {
    /** 警告の出力先. */
    private static final Logger LOGGER = LoggerFactory.getLogger(NeoForgeConfigFile.class);

    /** 置き換えると権限がumaskどおりに戻り, 他のユーザーに読まれることがあるので, 上書きする. */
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
            throw new SugException(
                    file + " could not be written: " + ConfigFileFailure.reasonOf(e), e);
        }
    }

    /**
     * 欠けた項目などをNeoForgeより先に直し, 権限を残して書く. NeoForgeは直したファイルを置き換えて書き, 権限をumaskどおりに戻すため. 元のファイルは.bakに残す.
     * 書けなければ警告を出し, NeoForgeに任せる.
     *
     * @param spec 項目の定義
     * @param file tomlファイル
     * @throws SugException tomlとして読めないとき
     */
    static void correct(ModConfigSpec spec, Path file) throws SugException {
        if (Files.notExists(file)) {
            return;
        }
        try (CommentedFileConfig config = open(file)) {
            load(config);
            if (!spec.isCorrect(config)) {
                ConfigBackup.backUp(file);
                spec.correct(config);
                config.save();
            }
        } catch (WritingException e) {
            LOGGER.warn(
                    "{} could not be written: {}. NeoForge will fix it",
                    file,
                    ConfigFileFailure.reasonOf(e));
        }
    }

    /** ファイルを読む. 読めないファイルは書き換えない. */
    private static void load(CommentedFileConfig config) throws SugException {
        try {
            config.load();
        } catch (ParsingException e) {
            throw new SugException(
                    config.getNioPath()
                            + " could not be read as TOML (UTF-8 without BOM): "
                            + ConfigFileFailure.reasonOf(e),
                    e);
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
}
