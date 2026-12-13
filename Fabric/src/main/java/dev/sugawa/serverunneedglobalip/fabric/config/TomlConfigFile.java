package dev.sugawa.serverunneedglobalip.fabric.config;

import com.electronwill.nightconfig.core.CommentedConfig;
import com.electronwill.nightconfig.core.Config;
import com.electronwill.nightconfig.core.file.CommentedFileConfig;
import com.electronwill.nightconfig.core.file.FileNotFoundAction;
import com.electronwill.nightconfig.core.io.ParsingException;
import com.electronwill.nightconfig.core.io.WritingException;
import com.electronwill.nightconfig.core.io.WritingMode;
import com.electronwill.nightconfig.toml.TomlFormat;
import dev.sugawa.serverunneedglobalip.core.SugException;
import dev.sugawa.serverunneedglobalip.core.config.ConfigItem;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** 1つのtomlファイルの値. 読み込み時に欠けた項目をデフォルトの値で足して書き戻す. */
final class TomlConfigFile {
    /** 警告の出力先. */
    private static final Logger LOGGER = LoggerFactory.getLogger(TomlConfigFile.class);

    /** Night Configはコメントの先頭に空白を足さないので,読みやすいよう1つ付ける. */
    private static final String COMMENT_PREFIX = " ";

    /** 置き換えると権限がumaskどおりに戻り, TOPICを他のユーザーに読まれることがあるので, 値を書くときは上書きする. */
    private static final WritingMode KEEP_PERMISSIONS = WritingMode.REPLACE;

    /** tomlファイル. */
    private final Path file;

    /** 項目名から値への対応. */
    private final Map<String, Object> values;

    private TomlConfigFile(Path file, Map<String, Object> values) {
        this.file = file;
        this.values = values;
    }

    /**
     * ファイルを読み, 欠けた項目を説明のコメント付きで足す.ファイルが無ければデフォルトの値で作る.
     *
     * @param file tomlファイル
     * @param items ファイルに持つ項目
     * @return 読んだ値
     * @throws ConfigFileException ファイルを読めないとき.ファイルは書き換えない
     */
    static TomlConfigFile load(Path file, List<ConfigItem<?>> items) throws ConfigFileException {
        try (CommentedFileConfig config = open(file, WritingMode.REPLACE_ATOMIC)) {
            read(config, file);
            if (addMissing(config, items)) {
                write(config, file);
            }
            return new TomlConfigFile(file, copyValues(config));
        }
    }

    /**
     * 項目の値を返す.
     *
     * @param name 項目名
     * @return 値.無ければnull
     */
    Object get(String name) {
        return values.get(name);
    }

    /**
     * ファイルを読み直し, 項目の値を書く. 他の項目, コメント, 順番, 権限は残す. 読み込み後の値は変えない.
     *
     * @param name 項目名
     * @param value 書く値
     * @throws SugException ファイルを読めないか, 書けないとき
     */
    void save(String name, Object value) throws SugException {
        try (CommentedFileConfig config = open(file, KEEP_PERMISSIONS)) {
            read(config, file);
            config.set(name, value);
            config.save();
        } catch (WritingException e) {
            throw new SugException(file + "に書き込めません: " + reasonOf(e), e);
        }
    }

    /** 項目名と値を取り出す. */
    private static Map<String, Object> copyValues(CommentedConfig config) {
        Map<String, Object> values = new HashMap<>();
        for (Config.Entry entry : config.entrySet()) {
            values.put(entry.getKey(), entry.getValue());
        }
        return values;
    }

    /** 無いファイルを空として扱うConfigを作る. */
    private static CommentedFileConfig open(Path file, WritingMode mode) {
        return CommentedFileConfig.builder(file, TomlFormat.instance())
                .sync()
                .preserveInsertionOrder()
                .writingMode(mode)
                .onFileNotFound(FileNotFoundAction.READ_NOTHING)
                .build();
    }

    /** ファイルを読む. */
    private static void read(CommentedFileConfig config, Path file) throws ConfigFileException {
        try {
            config.load();
        } catch (ParsingException | WritingException e) {
            throw new ConfigFileException(file, reasonOf(e), e);
        }
    }

    /** 原因があれば原因の内容を, 無ければ例外のメッセージを返す. */
    private static String reasonOf(RuntimeException e) {
        return e.getCause() == null ? e.getMessage() : e.getCause().toString();
    }

    /** 欠けた項目をデフォルトの値で足す. */
    private static boolean addMissing(CommentedConfig config, List<ConfigItem<?>> items) {
        boolean added = false;
        for (ConfigItem<?> item : items) {
            if (!config.contains(item.name())) {
                config.set(item.name(), item.defaultValue());
                config.setComment(item.name(), COMMENT_PREFIX + item.description());
                added = true;
            }
        }
        return added;
    }

    /** ファイルに書く.書けなければ警告を出して続ける. */
    private static void write(CommentedFileConfig config, Path file) {
        try {
            Files.createDirectories(file.toAbsolutePath().getParent());
            config.save();
        } catch (IOException | WritingException e) {
            LOGGER.warn(
                    "{} could not be written: {}. Continuing with the values read and the"
                            + " defaults.",
                    file,
                    e.getMessage());
        }
    }
}
