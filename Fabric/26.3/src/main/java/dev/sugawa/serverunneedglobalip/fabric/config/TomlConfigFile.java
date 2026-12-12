package dev.sugawa.serverunneedglobalip.fabric.config;

import com.electronwill.nightconfig.core.CommentedConfig;
import com.electronwill.nightconfig.core.Config;
import com.electronwill.nightconfig.core.file.CommentedFileConfig;
import com.electronwill.nightconfig.core.file.FileNotFoundAction;
import com.electronwill.nightconfig.core.io.ParsingException;
import com.electronwill.nightconfig.core.io.WritingException;
import com.electronwill.nightconfig.core.io.WritingMode;
import com.electronwill.nightconfig.toml.TomlFormat;
import dev.sugawa.serverunneedglobalip.core.config.ConfigItem;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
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

    /** 項目名から値への対応. */
    private final Map<String, Object> values;

    private TomlConfigFile(Map<String, Object> values) {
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
        try (CommentedFileConfig config = open(file)) {
            read(config, file);
            CommentedConfig missing = addMissing(config, items);
            if (!missing.isEmpty()) {
                write(missing, hasTable(config), file);
            }
            return new TomlConfigFile(copyValues(config));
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

    /** 項目名と値を取り出す. */
    private static Map<String, Object> copyValues(CommentedConfig config) {
        Map<String, Object> values = new HashMap<>();
        for (Config.Entry entry : config.entrySet()) {
            values.put(entry.getKey(), entry.getValue());
        }
        return values;
    }

    /** 無いファイルを空として扱うConfigを作る. */
    private static CommentedFileConfig open(Path file) {
        return CommentedFileConfig.builder(file, TomlFormat.instance())
                .sync()
                .preserveInsertionOrder()
                .writingMode(WritingMode.REPLACE_ATOMIC)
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

    /** 欠けた項目をデフォルトの値でconfigに足し,足した項目だけを返す. */
    private static CommentedConfig addMissing(CommentedConfig config, List<ConfigItem<?>> items) {
        CommentedConfig missing = CommentedConfig.inMemory();
        for (ConfigItem<?> item : items) {
            if (!config.contains(item.name())) {
                config.set(item.name(), item.defaultValue());
                missing.set(item.name(), item.defaultValue());
                missing.setComment(item.name(), COMMENT_PREFIX + item.description());
            }
        }
        return missing;
    }

    /** テーブルがあれば,末尾に足した項目はテーブルの中に入ってしまう. */
    private static boolean hasTable(CommentedConfig config) {
        return config.entrySet().stream().anyMatch(entry -> entry.getValue() instanceof Config);
    }

    /** 元の内容は変えず,足す項目を末尾 (テーブルがあれば先頭) に足して書く.書けなければ警告を出して続ける. */
    private static void write(CommentedConfig missing, boolean beforeOriginal, Path file) {
        try {
            String original = Files.exists(file) ? Files.readString(file) : "";
            String added = TomlFormat.instance().createWriter().writeToString(missing);
            replaceAtomically(file, beforeOriginal ? added + original : joined(original, added));
        } catch (IOException | WritingException e) {
            LOGGER.warn(
                    "{} could not be written: {}. Continuing with the values read and the"
                            + " defaults.",
                    file,
                    e.getMessage());
        }
    }

    /** 元の内容の末尾が改行でなければ改行を足して,続きをつなげる. */
    private static String joined(String original, String added) {
        boolean needsNewline = !original.isEmpty() && !original.endsWith("\n");
        return original + (needsNewline ? "\n" : "") + added;
    }

    /** 一時ファイルに書いてから置き換え,途中で失敗しても元のファイルを壊さない. */
    private static void replaceAtomically(Path file, String content) throws IOException {
        Path absolute = file.toAbsolutePath();
        Files.createDirectories(absolute.getParent());
        Path temporary =
                Files.createTempFile(absolute.getParent(), file.getFileName() + ".", ".tmp");
        try {
            Files.writeString(temporary, content);
            Files.move(temporary, absolute, StandardCopyOption.ATOMIC_MOVE);
        } finally {
            Files.deleteIfExists(temporary);
        }
    }
}
